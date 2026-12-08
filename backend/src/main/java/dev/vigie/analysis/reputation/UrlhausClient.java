package dev.vigie.analysis.reputation;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import dev.vigie.domain.Reason;
import dev.vigie.domain.Severity;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.List;

/**
 * URLhaus (abuse.ch) : base de liens qui distribuent des logiciels malveillants.
 * Requête : {@code POST /v1/url/} avec le champ {@code url} et l'en-tête {@code Auth-Key}.
 * Clé gratuite : https://auth.abuse.ch/
 */
public class UrlhausClient implements ReputationProvider {

    public static final String NAME = "urlhaus";

    private final RestClient http;
    private final String authKey;

    public UrlhausClient(RestClient.Builder builder, ReputationProperties.Urlhaus config) {
        this.http = builder.baseUrl(config.baseUrl()).build();
        this.authKey = config.authKey();
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public boolean enabled() {
        return authKey != null && !authKey.isBlank();
    }

    @Override
    public ReputationResult check(String url) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("url", url);
        Response response = http.post()
                .uri("/v1/url/")
                .header("Auth-Key", authKey)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(Response.class);

        if (response == null || response.queryStatus() == null) {
            return ReputationResult.unknown(NAME);
        }
        return switch (response.queryStatus()) {
            case "ok" -> ReputationResult.malicious(NAME, reasonFor(response));
            case "no_results" -> ReputationResult.notListed(NAME);
            default -> ReputationResult.unknown(NAME);
        };
    }

    private static Reason reasonFor(Response r) {
        String status = "online".equals(r.urlStatus()) ? " Il est encore actif." : "";
        return new Reason("URLHAUS_LISTED", Severity.DANGER, 60,
                "Ce lien est signalé par URLhaus (abuse.ch) comme distribuant un logiciel malveillant." + status);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(@JsonProperty("query_status") String queryStatus,
                    @JsonProperty("url_status") String urlStatus,
                    String threat,
                    List<String> tags) {
    }
}
