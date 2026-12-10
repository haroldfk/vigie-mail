package dev.vigie.analysis.reputation;

public enum ReputationVerdict {
    /** Le service connaît ce lien comme malveillant. */
    MALICIOUS,
    /** Signal faible, sans preuve de malveillance (ex. domaine créé très récemment). */
    SUSPICIOUS,
    /** Le service ne connaît pas ce lien. */
    NOT_LISTED,
    /** Pas de réponse exploitable (erreur, délai dépassé). */
    UNKNOWN
}
