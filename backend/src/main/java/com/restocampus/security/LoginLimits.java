package com.restocampus.security;

import com.restocampus.exception.RateLimitException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** Count pending checks before starting the expensive PBKDF2 operation. */
public final class LoginLimits {
    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final int MAX_KEYS = 20_000;
    private final Clock clock;
    private final Map<String, Window> attempts = new HashMap<>();
    private Instant nextCleanup = Instant.MIN;

    private record Window(Instant end, int count) {}

    public LoginLimits(Clock clock) { this.clock = clock; }

    public synchronized void begin(String ip, String email) {
        Instant now = clock.instant();
        if (!now.isBefore(nextCleanup)) {
            attempts.values().removeIf(window -> !now.isBefore(window.end()));
            nextCleanup = now.plusSeconds(10);
        }
        count("ip:" + ip, 60, now);
        count("user:" + email, 5, now);
    }

    private void count(String key, int limit, Instant now) {
        Window current = attempts.get(key);
        if (current == null && attempts.size() >= MAX_KEYS) throw new RateLimitException();
        if (current == null || !now.isBefore(current.end())) {
            attempts.put(key, new Window(now.plus(WINDOW), 1));
        } else {
            if (current.count() >= limit) throw new RateLimitException();
            attempts.put(key, new Window(current.end(), current.count() + 1));
        }
    }

    public synchronized void success(String email) {
        attempts.remove("user:" + email);
    }
}
