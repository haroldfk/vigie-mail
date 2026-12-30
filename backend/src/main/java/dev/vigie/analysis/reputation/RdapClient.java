package dev.vigie.analysis.reputation;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import dev.vigie.analysis.url.ParsedUrl;
import dev.vigie.domain.Reason;
import dev.vigie.domain.Severity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Âge du domaine via RDAP (le successeur de WHOIS, en JSON).
 * <ol>
 *   <li>La liste « bootstrap » de l'IANA dit quel serveur RDAP gère chaque extension
 *       (.com → Verisign, .fr → AFNIC...). Elle est gardée 24 h.</li>
 *   <li>On demande {@code GET <serveur>domain/<nom>} et on lit l'événement « registration ».</li>
 * </ol>
 * Un domaine créé il y a quelques jours est un signal classique d'arnaque : les escrocs
 * enregistrent des domaines jetables juste avant une campagne.
 */
public class RdapClient implements ReputationProvider {

    public static final String NAME = "rdap";

    private static final Logger log = LoggerFactory.getLogger(RdapClient.class);

    static final Duration VERY_RECENT = Duration.ofDays(7);
    static final Duration RECENT = Duration.ofDays(30);
    private static final Duration BOOTSTRAP_TTL = Duration.ofHours(24);
    private static final Pattern IPV4 = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");

    private final RestClient http;
    private final ReputationProperties.Rdap config;
    private final Clock clock;
    private final Map<String, Instant> registrationByDomain = new ConcurrentHashMap<>();
    private volatile Bootstrap bootstrap;

    public RdapClient(RestClient.Builder builder, ReputationProperties.Rdap config, Clock clock) {
        this.http = builder.build();
        this.config = config;
        this.clock = clock;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public boolean enabled() {
        return config.enabled();
    }

    @Override
    public ReputationResult check(String rawUrl) {
        ParsedUrl url = ParsedUrl.parse(rawUrl);
        if (IPV4.matcher(url.asciiHost()).matches() || url.asciiHost().startsWith("[")) {
            return ReputationResult.notListed(NAME);    // une adresse IP n'a pas de date d'enregistrement
        }
        String domain = url.registrableDomain();
        if (registrationByDomain.size() > 10_000) {
            registrationByDomain.clear();    // garde-fou mémoire, en attendant le cache Redis
        }
        Optional<String> server = serverFor(domain);
        if (server.isEmpty()) {
            return ReputationResult.notListed(NAME);    // extension sans RDAP (.io, .de...) : rien à vérifier
        }
        // Seules les dates trouvées sont gardées : un domaine absent aujourd'hui peut être créé demain.
        Instant registered = registrationByDomain.computeIfAbsent(domain, d -> lookup(server.get(), d).orElse(null));
        if (registered == null) {
            return ReputationResult.unknown(NAME);
        }
        Duration age = Duration.between(registered, clock.instant());
        return reasonFor(age).map(r -> ReputationResult.suspicious(NAME, r))
                .orElseGet(() -> ReputationResult.notListed(NAME));
    }

    static Optional<Reason> reasonFor(Duration age) {
        long days = Math.max(0, age.toDays());
        String quand = days == 0 ? "aujourd'hui" : days == 1 ? "hier" : "il y a " + days + " jours";
        if (age.compareTo(VERY_RECENT) < 0) {
            return Optional.of(new Reason("DOMAIN_VERY_RECENT", Severity.WARNING, 30,
                    "Le site a été créé " + quand + " : les arnaques utilisent souvent des sites tout neufs."));
        }
        if (age.compareTo(RECENT) < 0) {
            return Optional.of(new Reason("DOMAIN_RECENT", Severity.WARNING, 15,
                    "Le site a été créé " + quand + "."));
        }
        return Optional.empty();
    }

    /** Charge la liste IANA à l'avance, pour que la première analyse ne dépasse pas le délai. */
    public void preload() {
        try {
            bootstrap = loadBootstrap();
        } catch (RuntimeException e) {
            log.warn("Liste RDAP de l'IANA non chargée au démarrage : {}", e.getMessage());
        }
    }

    private Optional<Instant> lookup(String server, String domain) {
        try {
            DomainResponse response = http.get()
                    .uri(server + "domain/" + domain)
                    .accept(MediaType.valueOf("application/rdap+json"), MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(DomainResponse.class);
            if (response == null || response.events() == null) {
                return Optional.empty();
            }
            return response.events().stream()
                    .filter(e -> "registration".equals(e.eventAction()) && e.eventDate() != null)
                    .map(e -> OffsetDateTime.parse(e.eventDate()).toInstant())
                    .findFirst();
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();    // domaine inconnu du registre
        }
    }

    Optional<String> serverFor(String domain) {
        String tld = domain.substring(domain.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        Bootstrap current = bootstrap;
        if (current == null || current.loadedAt().plus(BOOTSTRAP_TTL).isBefore(clock.instant())) {
            current = loadBootstrap();
            bootstrap = current;
        }
        String server = current.serverByTld().get(tld);
        if (server == null) {
            return Optional.empty();
        }
        return Optional.of(server.endsWith("/") ? server : server + "/");
    }

    private Bootstrap loadBootstrap() {
        BootstrapResponse response = http.get().uri(config.bootstrapUrl()).retrieve().body(BootstrapResponse.class);
        Map<String, String> servers = new HashMap<>();
        if (response != null && response.services() != null) {
            // Chaque service : [ [extensions...], [urls des serveurs...] ]. On préfère l'URL en https.
            for (List<List<String>> service : response.services()) {
                if (service.size() < 2 || service.get(1).isEmpty()) {
                    continue;
                }
                String url = service.get(1).stream().filter(u -> u.startsWith("https://")).findFirst()
                        .orElse(service.get(1).getFirst());
                service.get(0).forEach(tld -> servers.put(tld.toLowerCase(Locale.ROOT), url));
            }
        }
        return new Bootstrap(Map.copyOf(servers), clock.instant());
    }

    private record Bootstrap(Map<String, String> serverByTld, Instant loadedAt) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record BootstrapResponse(List<List<List<String>>> services) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record DomainResponse(List<Event> events) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Event(String eventAction, String eventDate) {
    }
}
