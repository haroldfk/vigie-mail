package dev.vigie.analysis.url;

import dev.vigie.analysis.reputation.ReputationService;
import dev.vigie.analysis.reputation.FakeProvider;
import dev.vigie.domain.Analysis;
import dev.vigie.domain.AnalysisStatus;
import dev.vigie.domain.Verdict;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UrlAnalyzerReputationTest {

    private static UrlAnalyzer analyzer(FakeProvider... providers) {
        return new UrlAnalyzer(new ReputationService(List.of(providers), Duration.ofMillis(300),
                Duration.ofHours(1), Clock.systemUTC()));
    }

    @Test
    void linkListedByAServiceIsDangerousEvenWithoutLocalSignal() {
        Analysis a = analyzer(new FakeProvider("urlhaus", true, 0, false, true))
                .analyze("https://example.com/facture.zip");

        assertThat(a.verdict()).isEqualTo(Verdict.DANGEROUS);
        assertThat(a.status()).isEqualTo(AnalysisStatus.COMPLETE);
        assertThat(a.reasons().getFirst().code()).isEqualTo("TEST");
    }

    @Test
    void allServicesAnsweredCleanIsComplete() {
        Analysis a = analyzer(new FakeProvider("a", true, 0, false, false), new FakeProvider("b", true, 0, false, false))
                .analyze("https://www.paypal.com/signin");

        assertThat(a.verdict()).isEqualTo(Verdict.SAFE);
        assertThat(a.status()).isEqualTo(AnalysisStatus.COMPLETE);
    }

    @Test
    void serviceDownMeansPartial() {
        Analysis a = analyzer(new FakeProvider("a", true, 0, true, false)).analyze("https://www.paypal.com/signin");

        assertThat(a.status()).isEqualTo(AnalysisStatus.PARTIAL);
    }

    @Test
    void noKeyConfiguredMeansPartial() {
        assertThat(new UrlAnalyzer().analyze("https://www.paypal.com/signin").status())
                .isEqualTo(AnalysisStatus.PARTIAL);
    }
}
