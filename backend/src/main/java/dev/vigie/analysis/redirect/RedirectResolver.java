package dev.vigie.analysis.redirect;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Suit les redirections HTTP d'un lien (301, 302, 303, 307, 308), une par une, sans
 * télécharger les pages : requêtes HEAD, et GET seulement si le site refuse HEAD.
 *
 * Garde-fous :
 * <ul>
 *   <li>au plus {@code maxHops} redirections ;</li>
 *   <li>un délai total maximum, pour que l'API reste rapide ;</li>
 *   <li>chaque adresse est résolue puis vérifiée par {@link AddressPolicy} avant d'être contactée (anti-SSRF).</li>
 * </ul>
 * Limite connue : entre la vérification DNS et la connexion, le DNS peut changer (« DNS rebinding »).
 * Le bac à sable isolé de mars ajoutera une barrière réseau (NetworkPolicies).
 */
public class RedirectResolver {

    private static final Logger log = LoggerFactory.getLogger(RedirectResolver.class);
    private static final Set<Integer> REDIRECT_CODES = Set.of(301, 302, 303, 307, 308);
    private static final String USER_AGENT = "VigieLinkChecker/0.1 (+https://github.com/haroldfk/vigie-mail)";

    private final RedirectProperties config;
    private final AddressPolicy addressPolicy;
    private final HttpClient http;

    public RedirectResolver(RedirectProperties config, AddressPolicy addressPolicy) {
        this.config = config;
        this.addressPolicy = addressPolicy;
        this.http = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)    // on suit nous-mêmes, pour tout contrôler
                .connectTimeout(config.timeout())
                .build();
    }

    public static RedirectResolver disabled() {
        return new RedirectResolver(new RedirectProperties(false, 0, Duration.ofMillis(1)), a -> false);
    }

    public boolean enabled() {
        return config.enabled();
    }

    public RedirectChain resolve(String url) {
        if (!enabled()) {
            return RedirectChain.notFollowed(url);
        }
        Instant deadline = Instant.now().plus(config.timeout());
        List<String> urls = new ArrayList<>(List.of(url));
        URI current = URI.create(url);
        try {
            for (int hop = 0; hop <= config.maxHops(); hop++) {
                if (!isAllowed(current)) {
                    return new RedirectChain(List.copyOf(urls), false, true);
                }
                Duration left = Duration.between(Instant.now(), deadline);
                if (left.isNegative() || left.isZero()) {
                    return new RedirectChain(List.copyOf(urls), false, false);
                }
                HttpResponse<Void> response = send(current, "HEAD", left);
                if (response.statusCode() == 405 || response.statusCode() == 501) {
                    response = send(current, "GET", left);
                }
                String location = response.headers().firstValue("Location").orElse(null);
                if (!REDIRECT_CODES.contains(response.statusCode()) || location == null) {
                    return new RedirectChain(List.copyOf(urls), true, false);    // destination atteinte
                }
                URI next = current.resolve(location.strip());
                String scheme = next.getScheme() == null ? "" : next.getScheme().toLowerCase();
                if (!scheme.equals("http") && !scheme.equals("https")) {
                    urls.add(next.toString());
                    return new RedirectChain(List.copyOf(urls), true, false);    // ex. redirection vers un fichier ou une appli
                }
                urls.add(next.toString());
                current = next;
            }
            return new RedirectChain(List.copyOf(urls), false, false);           // trop de redirections
        } catch (IOException | IllegalArgumentException e) {
            // Le type d'erreur seulement : le message peut contenir le nom du site (RGPD).
            log.warn("Redirections non suivies pour un lien : {}", e.getClass().getSimpleName());
            return new RedirectChain(List.copyOf(urls), false, false);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new RedirectChain(List.copyOf(urls), false, false);
        }
    }

    /**
     * Vrai si toutes les adresses du site sont publiques.
     *
     * @throws UnknownHostException si le site est introuvable (DNS) : on ne sait rien de lui,
     *                              ce n'est pas une tentative d'accès au réseau interne
     */
    private boolean isAllowed(URI uri) throws UnknownHostException {
        String host = uri.getHost();
        if (host == null) {
            throw new UnknownHostException("nom de site illisible");
        }
        for (InetAddress address : InetAddress.getAllByName(host)) {
            if (!addressPolicy.allowed(address)) {
                log.warn("Redirection refusée vers une adresse interne");
                return false;
            }
        }
        return true;
    }

    private HttpResponse<Void> send(URI uri, String method, Duration timeout) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .method(method, HttpRequest.BodyPublishers.noBody())
                .timeout(timeout)
                .header("User-Agent", USER_AGENT)
                .build();
        return http.send(request, HttpResponse.BodyHandlers.discarding());
    }
}
