package dev.vigie.analysis.url;

import dev.vigie.domain.Analysis;
import dev.vigie.domain.Reason;
import dev.vigie.domain.Verdict;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Rejoue les liens de samples/urls/urls.csv : chaque nouvelle règle doit garder ce jeu au vert. */
class UrlSamplesTest {

    private final UrlAnalyzer analyzer = new UrlAnalyzer();

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvFileSource(files = "../samples/urls/urls.csv", numLinesToSkip = 1)
    void sampleHasExpectedVerdict(String url, Verdict expected, String note) {
        Analysis a = analyzer.analyze(url);
        assertThat(a.verdict())
                .as("%s (%s) : %s", url, note, a.reasons().stream().map(Reason::code).toList())
                .isEqualTo(expected);
    }
}
