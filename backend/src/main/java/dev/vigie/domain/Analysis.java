package dev.vigie.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Résultat d'une analyse. On ne garde jamais le contenu analysé lui-même (RGPD) :
 * seulement le verdict, le score et les raisons.
 */
public record Analysis(UUID id, AnalysisStatus status, Verdict verdict, int score, List<Reason> reasons,
                       Instant createdAt) {

    public static Analysis partial(List<Reason> reasons) {
        return of(reasons, AnalysisStatus.PARTIAL);
    }

    public static Analysis of(List<Reason> reasons, AnalysisStatus status) {
        int score = Math.min(100, reasons.stream().mapToInt(Reason::points).sum());
        // Un seul signal fort (usurpation, adresse IP...) suffit pour un verdict « Dangereux ».
        boolean strongSignal = reasons.stream().anyMatch(r -> r.severity() == Severity.DANGER);
        Verdict verdict = strongSignal ? Verdict.DANGEROUS : Verdict.fromScore(score);
        return new Analysis(UUID.randomUUID(), status, verdict, score,
                List.copyOf(reasons), Instant.now());
    }
}
