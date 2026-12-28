package com.restocampus.security;

import com.restocampus.exception.*;
import org.junit.jupiter.api.Test;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class SecurityTest {
    private static final class TestClock extends Clock {
        Instant now = Instant.EPOCH;
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        public Instant instant() { return now; }
    }

    @Test void passwordVerificationUsesIndividualSalts() {
        String password = "étudiant de l'année";
        String first = Passwords.hash(password);
        String second = Passwords.hash(password);
        assertNotEquals(first, second);
        assertFalse(first.contains(password));
        assertTrue(Passwords.verify(password, first));
        assertFalse(Passwords.verify("other password", second));
        assertFalse(Passwords.verify(password, "pbkdf2-sha256$600000$bad$%"));
        assertThrows(ValidationException.class, () -> Passwords.hash("short"));
        assertThrows(ValidationException.class, () -> Passwords.hash("x".repeat(129)));
    }

    @Test void grantsExpireAtTheDeadlineAndCanBeRevokedSeparately() {
        TestClock clock = new TestClock();
        var store = new TokenStore(clock);
        String first = store.issue(7);
        String second = store.issue(7);
        String other = store.issue(8);
        assertNotEquals(first, second);
        store.revoke(first);
        assertThrows(AuthentificationException.class, () -> store.resolve(first));
        assertEquals(7L, store.resolve(second));
        store.revokeUser(7);
        assertThrows(AuthentificationException.class, () -> store.resolve(second));
        clock.now = clock.now.plus(Duration.ofHours(8)).minusSeconds(1);
        assertEquals(8L, store.resolve(other));
        clock.now = clock.now.plusSeconds(1);
        assertThrows(AuthentificationException.class, () -> store.resolve(other));
        assertThrows(AuthentificationException.class, () -> store.resolve(null));
    }

    @Test void loginChecksAreLimitedByBothAccountAndSource() {
        TestClock clock = new TestClock();
        var limits = new LoginLimits(clock);
        for (int i = 0; i < 5; i++) limits.begin("host" + i, "student");
        assertThrows(RateLimitException.class, () -> limits.begin("another", "student"));
        clock.now = clock.now.plusSeconds(60);
        limits.begin("another", "student");
        for (int i = 0; i < 60; i++) {
            limits.begin("one-host", "account" + i);
            limits.success("account" + i);
        }
        assertThrows(RateLimitException.class, () -> limits.begin("one-host", "new-account"));
    }
}
