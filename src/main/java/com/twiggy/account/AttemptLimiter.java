package com.twiggy.account;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Counts tries per key, for example wrong passwords per email, and starts again when the time is over. */
class AttemptLimiter {

    private record Count(int tries, Instant until) {}

    private final Map<String, Count> counts = new ConcurrentHashMap<>();    // in memory: we run one server
    private final int max;
    private final Duration window;
    private final Clock clock;

    AttemptLimiter(int max, Duration window, Clock clock) {
        this.max = max;
        this.window = window;
        this.clock = clock;
    }

    boolean isFull(String key) {
        Count count = counts.get(key);
        return count != null && !isOver(count) && count.tries() >= max;
    }

    void add(String key) {
        counts.values().removeIf(this::isOver);     // forget old ones, or the map grows forever
        counts.merge(key, new Count(1, clock.instant().plus(window)),
                (old, first) -> new Count(old.tries() + 1, old.until()));
    }

    void clear(String key) {
        counts.remove(key);
    }

    private boolean isOver(Count count) {
        return !clock.instant().isBefore(count.until());
    }
}
