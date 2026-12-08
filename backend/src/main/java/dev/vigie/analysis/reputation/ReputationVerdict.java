package dev.vigie.analysis.reputation;

public enum ReputationVerdict {
    /** Le service connaît ce lien comme malveillant. */
    MALICIOUS,
    /** Le service ne connaît pas ce lien. */
    NOT_LISTED,
    /** Pas de réponse exploitable (erreur, délai dépassé). */
    UNKNOWN
}
