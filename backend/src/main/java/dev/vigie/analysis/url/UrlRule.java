package dev.vigie.analysis.url;

import dev.vigie.domain.Reason;

import java.util.Optional;

/** Une règle d'analyse de lien : renvoie une raison si elle détecte quelque chose. */
public interface UrlRule {

    Optional<Reason> check(ParsedUrl url);
}
