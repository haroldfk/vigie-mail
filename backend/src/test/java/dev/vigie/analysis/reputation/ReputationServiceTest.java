package dev.vigie.analysis.reputation;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReputationServiceTest {

    private static ReputationService service(Clock clock, ReputationProvider... providers) {
        return new ReputationService(List.of(providers), Duration.ofMillis(300), Duration.ofHours(1), clock);
    }

    @Test
    void disabledProvidersAreIgnored() {
        var off = new FakeProvider("off", false, 0, false, true);
        var svc = service(Clock.systemUTC(), off);

        assertThat(svc.hasProviders()).isFalse();
        assertThat(svc.check("https://example.com")).isEmpty();
        assertThat(off.calls).hasValue(0);
    }

    @Test
    void slowProviderTimesOutAsUnknown() {
        var slow = new FakeProvider("slow", true, 2_000, false, true);
        var fast = new FakeProvider("fast", true, 0, false, false);
        long start = System.nanoTime();

        List<ReputationResult> results = service(Clock.systemUTC(), slow, fast).check("https://example.com");

        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofMillis(1_500));
        assertThat(results).extracting(ReputationResult::verdict)
                .containsExactly(ReputationVerdict.UNKNOWN, ReputationVerdict.NOT_LISTED);
    }

    @Test
    void failingProviderIsUnknown() {
        var broken = new FakeProvider("broken", true, 0, true, false);

        assertThat(service(Clock.systemUTC(), broken).check("https://example.com"))
                .extracting(ReputationResult::verdict).containsExactly(ReputationVerdict.UNKNOWN);
    }

    @Test
    void answersAreCachedUntilExpiry() {
        var provider = new FakeProvider("p", true, 0, false, true);
        var clock = new MutableClock(Instant.parse("2026-12-08T10:00:00Z"));
        var svc = service(clock, provider);

        svc.check("https://example.com/a");
        svc.check("https://example.com/a");
        assertThat(provider.calls).hasValue(1);

        clock.now = clock.now.plus(Duration.ofHours(2));
        svc.check("https://example.com/a");
        assertThat(provider.calls).hasValue(2);
    }

    @Test
    void failuresAreNotCached() {
        var broken = new FakeProvider("broken", true, 0, true, false);
        var svc = service(Clock.systemUTC(), broken);

        svc.check("https://example.com");
        svc.check("https://example.com");
        assertThat(broken.calls).hasValue(2);
    }

    static class MutableClock extends Clock {
        Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
