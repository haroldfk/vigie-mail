package dev.vigie.analysis.url;

import dev.vigie.domain.Reason;
import dev.vigie.domain.Severity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class BrandImpersonationRuleTest {

    private final BrandImpersonationRule rule = new BrandImpersonationRule(BrandCatalog.defaults());

    private Optional<Reason> check(String host) {
        return rule.check(ParsedUrl.parse("https://" + host + "/"));
    }

    @ParameterizedTest
    @CsvSource({
            "paypa1.com, paypal",
            "paypai.com, paypal",
            "1mpots-gouv.com, impots",
            "m1crosoft.com, microsoft",
            "rnicrosoft-support.com, microsoft",
            "netfl1x.com, netflix",
            "amazón.com, amazon",
            "xn--pypal-4ve.com, paypal",
            "gооgle.com, google"})
    void lookalikeCharactersAreDangerous(String host, String brand) {
        assertThat(check(host)).hasValueSatisfying(r -> {
            assertThat(r.severity()).isEqualTo(Severity.DANGER);
            assertThat(r.message()).contains("« " + brand + " »", "se ressemblent");
        });
    }

    @ParameterizedTest
    @CsvSource({
            "microsfot.com, microsoft, DANGER",
            "netflx.com, netflix, DANGER",
            "login.collissimo-suivi.com, colissimo, DANGER",
            "societe-generalle.com, societegenerale, DANGER",
            "amazom.fr, amazon, WARNING",
            "gooogle.com, google, WARNING"})
    void typosAreFlaggedAccordingToNameLength(String host, String brand, Severity severity) {
        assertThat(check(host)).hasValueSatisfying(r -> {
            assertThat(r.severity()).isEqualTo(severity);
            assertThat(r.message()).contains("« " + brand + " »", "à une lettre près");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // Domaines officiels moins évidents
            "login.microsoftonline.com", "blog.google", "www.amazon.it", "www.google.co.uk", "www.orange.cm",
            // Mots et marques proches
            "www.lacoste.com", "paypay.ne.jp", "www.amazone.de", "orangerie.fr", "grange.fr", "amelie-photo.fr",
            "imports.com", "pineapple.com", "goggle.com",
            // Accents
            "crédit-municipal.fr", "café.fr"})
    void legitimateNamesAreNotFlagged(String host) {
        assertThat(check(host)).isEmpty();
    }

    @Test
    void oneEditCoversTheFourKindsOfTypo() {
        assertThat(BrandImpersonationRule.isOneEditAway("netfliix", "netflix")).as("ajout").isTrue();
        assertThat(BrandImpersonationRule.isOneEditAway("netflx", "netflix")).as("oubli").isTrue();
        assertThat(BrandImpersonationRule.isOneEditAway("netflex", "netflix")).as("changement").isTrue();
        assertThat(BrandImpersonationRule.isOneEditAway("nteflix", "netflix")).as("inversion").isTrue();
        assertThat(BrandImpersonationRule.isOneEditAway("netflix", "netflix")).as("identique").isFalse();
        assertThat(BrandImpersonationRule.isOneEditAway("ntefliix", "netflix")).as("deux fautes").isFalse();
    }
}
