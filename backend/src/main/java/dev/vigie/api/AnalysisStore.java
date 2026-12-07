package dev.vigie.api;

import dev.vigie.domain.Analysis;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stockage temporaire en mémoire, remplacé par PostgreSQL en semaine 2.
 * Les résultats expirent après 24 h.
 */
@Component
public class AnalysisStore {

    private static final Duration TTL = Duration.ofHours(24);

    private final Map<UUID, Analysis> analyses = new ConcurrentHashMap<>();

    public Analysis save(Analysis analysis) {
        analyses.values().removeIf(a -> a.createdAt().isBefore(Instant.now().minus(TTL)));
        analyses.put(analysis.id(), analysis);
        return analysis;
    }

    public Optional<Analysis> find(UUID id) {
        return Optional.ofNullable(analyses.get(id));
    }
}
