package dev.vigie.domain;

public enum AnalysisStatus {
    /** Analyse créée, rien de calculé. */
    PENDING,
    /** Analyse rapide faite ; les vérifications externes (réputation, bac à sable) restent à faire. */
    PARTIAL,
    /** Toutes les vérifications sont faites. */
    COMPLETE
}
