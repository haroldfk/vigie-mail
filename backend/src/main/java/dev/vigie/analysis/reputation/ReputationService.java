package dev.vigie.analysis.reputation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Interroge en parallèle les services de réputation activés, avec un délai maximum,
 * et garde les réponses en cache. Le cache est indexé par l'empreinte SHA-256 du lien :
 * le lien lui-même n'est pas conservé (RGPD). Redis remplacera ce cache en semaine 2–3.
 */
public class ReputationService {

    private static final Logger log = LoggerFactory.getLogger(ReputationService.class);

    private final List<ReputationProvider> providers;
    private final Duration timeout;
    private final Duration cacheTtl;
    private final Clock clock;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Map<String, CachedResult> cache = new ConcurrentHashMap<>();

    public ReputationService(List<ReputationProvider> providers, Duration timeout, Duration cacheTtl, Clock clock) {
        this.providers = providers.stream().filter(ReputationProvider::enabled).toList();
        this.timeout = timeout;
        this.cacheTtl = cacheTtl;
        this.clock = clock;
        log.info("Services de réputation actifs : {}",
                this.providers.isEmpty() ? "aucun (clés absentes)" : this.providers.stream().map(ReputationProvider::name).toList());
    }

    /** Un service sans fournisseur actif : utile aux tests et quand aucune clé n'est configurée. */
    public static ReputationService disabled() {
        return new ReputationService(List.of(), Duration.ofSeconds(1), Duration.ofHours(1), Clock.systemUTC());
    }

    public boolean hasProviders() {
        return !providers.isEmpty();
    }

    public List<ReputationResult> check(String url) {
        if (providers.isEmpty()) {
            return List.of();
        }
        List<CompletableFuture<ReputationResult>> futures = providers.stream()
                .map(p -> cached(p, url)
                        .map(CompletableFuture::completedFuture)
                        .orElseGet(() -> CompletableFuture.supplyAsync(() -> query(p, url), executor)
                                .orTimeout(timeout.toMillis(), TimeUnit.MILLISECONDS)
                                .exceptionally(e -> tooSlow(p))))
                .toList();
        return futures.stream().map(CompletableFuture::join).toList();
    }

    private ReputationResult tooSlow(ReputationProvider provider) {
        log.warn("Service {} trop lent : pas de réponse en {} ms", provider.name(), timeout.toMillis());
        return ReputationResult.unknown(provider.name());
    }

    private ReputationResult query(ReputationProvider provider, String url) {
        try {
            ReputationResult result = provider.check(url);
            if (result.answered()) {
                cache.put(key(provider, url), new CachedResult(result, clock.instant().plus(cacheTtl)));
            } else {
                log.warn("Service {} : réponse sans information sur ce lien", provider.name());
            }
            return result;
        } catch (RuntimeException e) {
            log.warn("Service {} indisponible : {}", provider.name(), e.getMessage());
            return ReputationResult.unknown(provider.name());
        }
    }

    private Optional<ReputationResult> cached(ReputationProvider provider, String url) {
        String key = key(provider, url);
        CachedResult hit = cache.get(key);
        if (hit == null) {
            return Optional.empty();
        }
        if (hit.expiresAt().isBefore(clock.instant())) {
            cache.remove(key);
            return Optional.empty();
        }
        return Optional.of(hit.result());
    }

    private static String key(ReputationProvider provider, String url) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(url.getBytes(StandardCharsets.UTF_8));
            return provider.name() + ":" + HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private record CachedResult(ReputationResult result, Instant expiresAt) {
    }
}
