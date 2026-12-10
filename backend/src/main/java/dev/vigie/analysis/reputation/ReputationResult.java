package dev.vigie.analysis.reputation;

import dev.vigie.domain.Reason;

import java.util.Optional;

/**
 * Réponse d'un service de réputation pour un lien.
 *
 * @param provider nom du service (urlhaus, safe-browsing)
 * @param verdict  ce que le service sait du lien
 * @param reason   la raison à afficher quand le lien est malveillant
 */
public record ReputationResult(String provider, ReputationVerdict verdict, Optional<Reason> reason) {

    public static ReputationResult malicious(String provider, Reason reason) {
        return new ReputationResult(provider, ReputationVerdict.MALICIOUS, Optional.of(reason));
    }

    public static ReputationResult suspicious(String provider, Reason reason) {
        return new ReputationResult(provider, ReputationVerdict.SUSPICIOUS, Optional.of(reason));
    }

    public static ReputationResult notListed(String provider) {
        return new ReputationResult(provider, ReputationVerdict.NOT_LISTED, Optional.empty());
    }

    public static ReputationResult unknown(String provider) {
        return new ReputationResult(provider, ReputationVerdict.UNKNOWN, Optional.empty());
    }

    public boolean answered() {
        return verdict != ReputationVerdict.UNKNOWN;
    }
}
