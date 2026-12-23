package dev.vigie.analysis.url;

import dev.vigie.domain.Analysis;
import dev.vigie.domain.Reason;
import dev.vigie.domain.Verdict;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlAnalyzerTest {

    private final UrlAnalyzer analyzer = new UrlAnalyzer();

    private static java.util.List<String> codes(Analysis a) {
        return a.reasons().stream().map(Reason::code).toList();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://www.paypal.com/signin",
            "https://www.impots.gouv.fr/accueil",
            "https://www.amazon.fr/gp/css/order-history",
            "https://www.pineapple.com",
            "https://github.com/haroldfk/vigie-mail"
    })
    void legitimateLinksAreSafe(String url) {
        Analysis a = analyzer.analyze(url);
        assertThat(a.verdict()).as(codes(a).toString()).isEqualTo(Verdict.SAFE);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://paypa1.com/login",
            "https://paypal-securite-compte.com/verif",
            "https://amaz0n-livraison.fr/colis",
            "https://ameli-remboursement.info/dossier",
            "https://secure.impots-gouv.fr.verification-dossier.com/"
    })
    void brandImpersonationIsDangerous(String url) {
        Analysis a = analyzer.analyze(url);
        assertThat(codes(a)).contains("BRAND_IMPERSONATION");
        assertThat(a.verdict()).isEqualTo(Verdict.DANGEROUS);
    }

    @Test
    void cyrillicLettersAreFlagged() {
        // « а » cyrillique (U+0430) à la place du « a » latin
        Analysis a = analyzer.analyze("https://pаypal.com/");
        assertThat(codes(a)).contains("NON_ASCII_DOMAIN");
        assertThat(a.verdict()).isEqualTo(Verdict.DANGEROUS);
    }

    @Test
    void wholeNameInCyrillicIsRecognizedAsTheBrand() {
        // « apple » écrit entièrement en cyrillique : aucun mélange d'alphabets, seule la marque le trahit
        Analysis a = analyzer.analyze("https://\u0430\u0440\u0440\u04CF\u0435.com/");
        assertThat(codes(a)).contains("BRAND_IMPERSONATION");
        assertThat(a.verdict()).isEqualTo(Verdict.DANGEROUS);
    }

    @Test
    void foreignAlphabetAloneIsAWeakSignal() {
        Analysis a = analyzer.analyze("https://\u043F\u0440\u0438\u043C\u0435\u0440.com/");
        assertThat(codes(a)).containsExactly("NON_ASCII_DOMAIN");
        assertThat(a.verdict()).isEqualTo(Verdict.SAFE);
    }

    @Test
    void atSignHidesRealHost() {
        Analysis a = analyzer.analyze("http://www.laposte.fr@198.51.100.7/suivi");
        assertThat(codes(a)).contains("AT_SIGN_IN_HOST", "IP_ADDRESS_HOST", "NOT_HTTPS");
        assertThat(a.verdict()).isEqualTo(Verdict.DANGEROUS);
        assertThat(a.score()).isLessThanOrEqualTo(100);
    }

    @Test
    void shortenerIsSuspiciousOnly() {
        Analysis a = analyzer.analyze("https://bit.ly/3abcde");
        assertThat(codes(a)).containsExactly("URL_SHORTENER");
        assertThat(a.verdict()).isEqualTo(Verdict.SAFE);
    }

    @Test
    void plainHttpWithShortenerIsSuspicious() {
        Analysis a = analyzer.analyze("http://bit.ly/3abcde");
        assertThat(a.verdict()).isEqualTo(Verdict.SUSPICIOUS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "javascript:alert(1)", "ftp://example.com/x", "https://", "pas un lien"})
    void invalidInputIsRejected(String url) {
        assertThatThrownBy(() -> analyzer.analyze(url)).isInstanceOf(InvalidUrlException.class);
    }
}
