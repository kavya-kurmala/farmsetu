package com.farmsetu.service;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple brute-force protection: after 5 wrong passwords for the same login name the account is
 * locked for 15 minutes. State is kept in memory (it resets when the application restarts).
 */
@Service
public class LoginAttemptService {

    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK = Duration.ofMinutes(15);

    private record Attempt(int failures, Instant lockedUntil) {
    }

    private final ConcurrentHashMap<String, Attempt> attempts = new ConcurrentHashMap<>();

    private static String key(String identifier) {
        return identifier == null ? "" : identifier.trim().toLowerCase();
    }

    public boolean isLocked(String identifier) {
        Attempt a = attempts.get(key(identifier));
        if (a == null || a.lockedUntil() == null) {
            return false;
        }
        if (Instant.now().isAfter(a.lockedUntil())) {
            attempts.remove(key(identifier));
            return false;
        }
        return true;
    }

    public void recordFailure(String identifier) {
        attempts.merge(key(identifier), new Attempt(1, null), (old, ignored) -> {
            int n = old.failures() + 1;
            return new Attempt(n, n >= MAX_FAILURES ? Instant.now().plus(LOCK) : null);
        });
    }

    public void recordSuccess(String identifier) {
        attempts.remove(key(identifier));
    }
}
