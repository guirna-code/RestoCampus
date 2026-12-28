package com.restocampus.security;

import com.restocampus.exception.AuthentificationException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Iterator;
import java.util.function.Supplier;
import java.util.concurrent.ConcurrentHashMap;

/** Single-process opaque bearer sessions. Restarting the server revokes every grant. */
public final class TokenStore {
    private static final Duration TTL = Duration.ofHours(8);
    private final SecureRandom random = new SecureRandom();
    private final Supplier<String> tokenSource = this::generate;
    private final Clock clock;
    private final ConcurrentHashMap<String, Grant> grants = new ConcurrentHashMap<>();
    private Instant nextCleanup = Instant.MIN;

    private record Grant(long userId, Instant expiry) {}

    public TokenStore(Clock clock) { this.clock = clock; }

    private String generate() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public synchronized String issue(long userId) {
        Instant now = clock.instant();
        if (!now.isBefore(nextCleanup)) {
            Iterator<Grant> iterator = grants.values().iterator();
            while (iterator.hasNext()) {
                if (!now.isBefore(iterator.next().expiry())) iterator.remove();
            }
            nextCleanup = now.plusSeconds(60);
        }
        String token;
        do {
            token = tokenSource.get();
        } while (grants.putIfAbsent(token, new Grant(userId, now.plus(TTL))) != null);
        return token;
    }

    public long resolve(String token) {
        if (token == null || token.length() != 43) throw new AuthentificationException();
        Grant grant = grants.get(token);
        if (grant == null) throw new AuthentificationException();
        if (!clock.instant().isBefore(grant.expiry())) {
            grants.remove(token, grant);
            throw new AuthentificationException();
        }
        return grant.userId();
    }

    public void revoke(String token) {
        if (token != null) grants.remove(token);
    }

    public synchronized void revokeUser(long id) {
        grants.values().removeIf(grant -> grant.userId() == id);
    }
}
