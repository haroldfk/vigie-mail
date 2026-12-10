package dev.vigie.analysis.email;

import dev.vigie.analysis.url.UrlAnalyzer;
import dev.vigie.domain.Analysis;
import dev.vigie.domain.Reason;
import dev.vigie.domain.Verdict;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** Rejoue les e-mails fictifs de samples/emails avec le verdict attendu (expected.csv). */
class EmailSamplesTest {

    private final EmailAnalyzer analyzer = new EmailAnalyzer(new UrlAnalyzer());

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvFileSource(files = "../samples/emails/expected.csv", numLinesToSkip = 1)
    void sampleHasExpectedVerdict(String file, Verdict expected, String signals) throws IOException {
        Analysis a = analyzer.analyze(Files.readAllBytes(Path.of("../samples/emails", file)));

        assertThat(a.verdict())
                .as("%s — attendu : %s — obtenu : %s", file, signals,
                        a.reasons().stream().map(Reason::code).toList())
                .isEqualTo(expected);
    }
}
