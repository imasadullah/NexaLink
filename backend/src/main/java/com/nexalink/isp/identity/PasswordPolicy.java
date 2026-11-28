package com.nexalink.isp.identity;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.BiPredicate;

public final class PasswordPolicy {
    private static final int MINIMUM_LENGTH = 8;
    private static final Collection<String> BLOCKLIST = List.of(
            "password", "password123", "12345678", "qwerty123", "admin123", "letmein123");

    public void validate(String password, String username) {
        if (password == null || password.length() < MINIMUM_LENGTH) {
            throw new IllegalArgumentException("Password must be at least 8 characters long.");
        }
        String normalized = password.toLowerCase(Locale.ROOT);
        String normalizedUsername = username == null ? "" : username.toLowerCase(Locale.ROOT);
        if (BLOCKLIST.contains(normalized) || (!normalizedUsername.isBlank() && normalized.contains(normalizedUsername))) {
            throw new IllegalArgumentException("Password is too common or contains the username.");
        }
    }

    public void validateNotReused(String password, Collection<String> recentHashes,
                                  BiPredicate<String, String> matchesHash) {
        if (recentHashes.stream().limit(3).anyMatch(hash -> matchesHash.test(password, hash))) {
            throw new IllegalArgumentException("Password was used recently.");
        }
    }
}
