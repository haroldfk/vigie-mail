package dev.vigie.analysis.url;

import dev.vigie.analysis.redirect.RedirectChain;
import dev.vigie.analysis.redirect.RedirectProperties;
import dev.vigie.analysis.redirect.RedirectResolver;
import dev.vigie.analysis.reputation.ReputationService;
import dev.vigie.domain.Analysis;
import dev.vigie.domain.Reason;
import dev.vigie.domain.Verdict;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UrlAnalyzerRedirectTest {

    /** Faux résolveur qui renvoie une chaîne écrite à l'avance. */
    private static RedirectResolver fixed(RedirectChain chain) {
        return new RedirectResolver(new RedirectProperties(true, 5, Duration.ofSeconds(1)), a -> true) {
            @Override
            public RedirectChain resolve(String url) {
                return chain;
            }
        };
    }

    private static Analysis analyze(String url, RedirectChain chain) {
        return new UrlAnalyzer(UrlRules.all(BrandCatalog.defaults()), ReputationService.disabled(), fixed(chain))
                .analyze(url);
    }

    @Test
    void shortenerHidingAFakePaypalIsDangerous() {
        Analysis a = analyze("https://bit.ly/3abcde",
                new RedirectChain(List.of("https://bit.ly/3abcde", "https://paypa1.com/login"), true, false));

        assertThat(a.verdict()).isEqualTo(Verdict.DANGEROUS);
        assertThat(a.reasons()).extracting(Reason::code)
                .contains("BRAND_IMPERSONATION", "REDIRECTS_TO", "URL_SHORTENER");
        assertThat(a.reasons().getFirst().message()).startsWith("Destination finale : ");
    }

    @Test
    void shortenerToOfficialSiteStaysSafe() {
        Analysis a = analyze("https://bit.ly/3abcde",
                new RedirectChain(List.of("https://bit.ly/3abcde", "https://www.laposte.fr/suivi"), true, false));

        assertThat(a.verdict()).isEqualTo(Verdict.SAFE);
        assertThat(a.reasons()).extracting(Reason::message).anyMatch(m -> m.contains("www.laposte.fr"));
    }

    @Test
    void longChainAddsWarning() {
        Analysis a = analyze("https://a.example/1", new RedirectChain(List.of(
                "https://a.example/1", "https://b.example/2", "https://c.example/3", "https://d.example/4"), true, false));

        assertThat(a.reasons()).extracting(Reason::code).contains("LONG_REDIRECT_CHAIN");
    }

    @Test
    void redirectToInternalNetworkIsDangerous() {
        Analysis a = analyze("https://example.com/x",
                new RedirectChain(List.of("https://example.com/x"), false, true));

        assertThat(a.verdict()).isEqualTo(Verdict.DANGEROUS);
        assertThat(a.reasons()).extracting(Reason::code).contains("REDIRECT_TO_INTERNAL");
    }

    @Test
    void sameHostRedirectAddsNothing() {
        Analysis a = analyze("https://www.paypal.com/", new RedirectChain(
                List.of("https://www.paypal.com/", "https://www.paypal.com/fr/home"), true, false));

        assertThat(a.reasons()).isEmpty();
    }
}
