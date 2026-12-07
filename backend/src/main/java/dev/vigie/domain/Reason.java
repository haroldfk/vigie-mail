package dev.vigie.domain;

/**
 * Une raison qui explique le verdict.
 *
 * @param code     identifiant stable, utilisé par le front et les tests (ex. URL_SHORTENER)
 * @param severity gravité affichée
 * @param points   poids dans le score de risque
 * @param message  explication en français simple
 */
public record Reason(String code, Severity severity, int points, String message) {
}
