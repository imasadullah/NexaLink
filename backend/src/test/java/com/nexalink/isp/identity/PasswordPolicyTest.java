package com.nexalink.isp.identity;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PasswordPolicyTest {
    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void bcryptUsesCostAtLeastTwelveAndMatchesOnlyOriginalPassword() {
        PasswordHasher hasher = new PasswordHasher();
        String hash = hasher.hash("fake-test-password");
        org.junit.jupiter.api.Assertions.assertTrue(hash.startsWith("$2a$12$") || hash.startsWith("$2b$12$"));
        org.junit.jupiter.api.Assertions.assertTrue(hasher.matches("fake-test-password", hash));
        org.junit.jupiter.api.Assertions.assertFalse(hasher.matches("other-password", hash));
        org.junit.jupiter.api.Assertions.assertFalse(hash.contains("fake-test-password"));
    }

    @Test
    void acceptsStrongPasswordNotContainingUsername() {
        assertDoesNotThrow(() -> policy.validate("correct-horse-blue-42", "cashier"));
    }

    @Test
    void rejectsShortCommonAndUsernamePasswords() {
        assertThrows(IllegalArgumentException.class, () -> policy.validate("short", "cashier"));
        assertThrows(IllegalArgumentException.class, () -> policy.validate("Password123", "cashier"));
        assertThrows(IllegalArgumentException.class, () -> policy.validate("cashier-secret", "cashier"));
    }

    @Test
    void usesConfiguredMinimumAndRejectsMoreThan72Utf8Bytes() {
        assertThrows(IllegalArgumentException.class, () -> policy.validate("12345678", "cashier", 12));
        assertDoesNotThrow(() -> policy.validate("strong synthetic 42", "cashier", 12));
        assertThrows(IllegalArgumentException.class,
                () -> policy.validate("é".repeat(37), "cashier", 8));
    }

    @Test
    void rejectsReuseOfAnyOfLastThreeHashes() {
        assertThrows(IllegalArgumentException.class,
                () -> policy.validateNotReused("candidate", List.of("old", "candidate", "older"), String::equals));
        assertDoesNotThrow(() -> policy.validateNotReused("new", List.of("old", "older"), String::equals));
    }
}
