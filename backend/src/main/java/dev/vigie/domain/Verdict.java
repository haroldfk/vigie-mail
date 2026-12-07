package dev.vigie.domain;

/** Verdict affiché à l'utilisateur. */
public enum Verdict {
    /** Rien d'anormal. */
    SAFE,
    /** Signaux faibles : à vérifier avant de cliquer. */
    SUSPICIOUS,
    /** Signaux forts d'arnaque. */
    DANGEROUS;

    /** Seuils du score de risque (0 à 100). */
    public static Verdict fromScore(int score) {
        if (score >= 60) {
            return DANGEROUS;
        }
        if (score >= 25) {
            return SUSPICIOUS;
        }
        return SAFE;
    }
}
