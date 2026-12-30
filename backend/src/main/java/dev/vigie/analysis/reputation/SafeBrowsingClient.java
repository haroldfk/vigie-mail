package dev.vigie.analysis.reputation;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import dev.vigie.domain.Reason;
import dev.vigie.domain.Severity;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Google Safe Browsing v5 : hameçonnage, logiciels malveillants, logiciels indésirables.
 * Requête : {@code GET /v5/urls:search?urls=...&alt=json&key=...} ; sans {@code alt=json},
 * Google répond en Protocol Buffers, que nous ne lisons pas. Usage non commercial uniquement
 * (pour un usage commercial, Google propose l'API Web Risk).
 */
public class SafeBrowsingClient implements ReputationProvider {

    public static final String NAME = "safe-browsing";

    private final RestClient http;
    private final String apiKey;

    public SafeBrowsingClient(RestClient.Builder builder, ReputationProperties.SafeBrowsing config) {
        this.http = builder.baseUrl(config.baseUrl()).build();
        this.apiKey = config.apiKey();
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public boolean enabled() {
        return apiKey != null && !apiKey.isBlank();
    }

    @Override
    public ReputationResult check(String url) {
        Response response = http.get()
                // Valeurs passées comme variables : « & », « + » ou « { » dans le lien sont bien encodés.
                .uri("/v5/urls:search?urls={url}&alt=json&key={key}", url, apiKey)
                .retrieve()
                .body(Response.class);

        if (response == null || response.threats() == null || response.threats().isEmpty()) {
            return ReputationResult.notListed(NAME);
        }
        Set<String> types = response.threats().stream()
                .filter(t -> t.threatTypes() != null)
                .flatMap(t -> t.threatTypes().stream())
                .collect(Collectors.toSet());
        return ReputationResult.malicious(NAME, reasonFor(types));
    }

    static Reason reasonFor(Set<String> types) {
        String what;
        if (types.contains("SOCIAL_ENGINEERING")) {
            what = "un site d'hameçonnage ou de tromperie";
        } else if (types.contains("MALWARE")) {
            what = "un site qui diffuse des logiciels malveillants";
        } else if (types.contains("UNWANTED_SOFTWARE") || types.contains("POTENTIALLY_HARMFUL_APPLICATION")) {
            what = "un site qui diffuse des logiciels indésirables";
        } else {
            what = "un site dangereux";
        }
        return new Reason("SAFE_BROWSING_LISTED", Severity.DANGER, 60,
                "Google Safe Browsing signale ce lien comme " + what + ".");
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(List<Threat> threats, String cacheDuration) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Threat(String url, List<String> threatTypes) {
    }
}
