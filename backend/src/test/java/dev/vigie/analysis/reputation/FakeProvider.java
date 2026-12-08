package dev.vigie.analysis.reputation;

import dev.vigie.domain.Reason;
import dev.vigie.domain.Severity;

import java.util.concurrent.atomic.AtomicInteger;

/** Faux service configurable pour les tests. */
public class FakeProvider implements ReputationProvider {
    final String name;
    final boolean enabled;
    final long delayMs;
    final boolean fails;
    final boolean malicious;
    public final AtomicInteger calls = new AtomicInteger();

    public FakeProvider(String name, boolean enabled, long delayMs, boolean fails, boolean malicious) {
        this.name = name;
        this.enabled = enabled;
        this.delayMs = delayMs;
        this.fails = fails;
        this.malicious = malicious;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public boolean enabled() {
        return enabled;
    }

    @Override
    public ReputationResult check(String url) {
        calls.incrementAndGet();
        if (delayMs > 0) {
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (fails) {
            throw new IllegalStateException("panne simulée");
        }
        return malicious
                ? ReputationResult.malicious(name, new Reason("TEST", Severity.DANGER, 60, "test"))
                : ReputationResult.notListed(name);
    }
}
