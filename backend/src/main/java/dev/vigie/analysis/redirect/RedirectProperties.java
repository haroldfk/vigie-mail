package dev.vigie.analysis.redirect;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Configuration du suivi des redirections (préfixe {@code vigie.redirects}). */
@ConfigurationProperties(prefix = "vigie.redirects")
public record RedirectProperties(Boolean enabled, Integer maxHops, Duration timeout) {

    public RedirectProperties {
        enabled = enabled == null || enabled;
        maxHops = maxHops == null ? 5 : maxHops;
        timeout = timeout == null ? Duration.ofMillis(1200) : timeout;
    }
}
