package dev.vigie.analysis.reputation;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuration des services de réputation (préfixe {@code vigie.reputation}).
 * Les clés viennent des variables d'environnement, jamais du dépôt.
 */
@ConfigurationProperties(prefix = "vigie.reputation")
public record ReputationProperties(Duration timeout, Duration cacheTtl, Urlhaus urlhaus, SafeBrowsing safeBrowsing) {

    public ReputationProperties {
        timeout = timeout == null ? Duration.ofMillis(1500) : timeout;
        cacheTtl = cacheTtl == null ? Duration.ofHours(6) : cacheTtl;
        urlhaus = urlhaus == null ? new Urlhaus(null, null) : urlhaus;
        safeBrowsing = safeBrowsing == null ? new SafeBrowsing(null, null) : safeBrowsing;
    }

    public record Urlhaus(String baseUrl, String authKey) {
        public Urlhaus {
            baseUrl = baseUrl == null || baseUrl.isBlank() ? "https://urlhaus-api.abuse.ch" : baseUrl;
        }
    }

    public record SafeBrowsing(String baseUrl, String apiKey) {
        public SafeBrowsing {
            baseUrl = baseUrl == null || baseUrl.isBlank() ? "https://safebrowsing.googleapis.com" : baseUrl;
        }
    }
}
