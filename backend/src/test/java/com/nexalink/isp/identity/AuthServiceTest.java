package com.nexalink.isp.identity;

import com.nexalink.isp.identity.application.AuthException;
import com.nexalink.isp.identity.application.AuthService;
import com.nexalink.isp.common.api.ApiValidationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class AuthServiceTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired AuthService auth;
    @Autowired PasswordHasher passwords;

    private String username;

    @AfterEach
    void cleanup() {
        if (username == null) return;
        jdbc.update("DELETE FROM login_history WHERE username_attempted = ?", username);
        jdbc.update("DELETE s FROM user_session s JOIN app_user u ON u.id=s.user_id WHERE u.username_normalized=?", username);
        jdbc.update("DELETE h FROM password_history h JOIN app_user u ON u.id=h.user_id WHERE u.username_normalized=?", username);
        jdbc.update("DELETE FROM app_user WHERE username_normalized = ?", username);
    }

    @Test
    void loginCreatesOpaqueServerSideSessionAndLogoutInvalidatesIt() {
        createUser();
        AuthService.LoginResult login = auth.login(username, "Safe synthetic pass 29", "test-agent");

        assertEquals(username, login.profile().username());
        assertEquals(10 * 60, login.profile().idleExpiresAt().getEpochSecond()
                - Instant.now().getEpochSecond(), 2);
        assertNotEquals(login.token(), jdbc.queryForObject("SELECT token_hash FROM user_session WHERE user_id = " +
                "(SELECT id FROM app_user WHERE username_normalized = ?)", String.class, username));
        assertDoesNotThrow(() -> auth.authenticate(login.token(), false));

        auth.logout(login.token());
        assertThrows(AuthException.class, () -> auth.authenticate(login.token(), false));
    }

    @Test
    void failedLoginsAreRecordedAndLockAccountAfterFiveAttempts() {
        createUser();
        for (int attempt = 1; attempt <= 4; attempt++) {
            assertEquals("AUTH_INVALID_CREDENTIALS", assertThrows(AuthException.class,
                    () -> auth.login(username, "wrong synthetic password", null)).code());
        }
        AuthException locked = assertThrows(AuthException.class,
                () -> auth.login(username, "wrong synthetic password", null));
        assertEquals("AUTH_ACCOUNT_LOCKED", locked.code());
        assertEquals(5, jdbc.queryForObject("SELECT COUNT(*) FROM login_history WHERE username_attempted=?", Integer.class, username));
    }

    @Test
    void passwordChangeChecksHistoryClearsForcedFlagAndEndsOtherSessions() {
        createUser();
        AuthService.LoginResult second = auth.login(username, "Safe synthetic pass 29", "test-agent");
        Instant now = Instant.now();
        long userId = jdbc.queryForObject("SELECT id FROM app_user WHERE username_normalized=?", Long.class, username);
        jdbc.update("INSERT INTO user_session (token_hash,user_id,created_at,last_activity_at,idle_expires_at,absolute_expires_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?)", "a".repeat(64), userId,
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(now),
                java.sql.Timestamp.from(now.plusSeconds(600)), java.sql.Timestamp.from(now.plusSeconds(43200)));
        long otherSession = jdbc.queryForObject("SELECT id FROM user_session WHERE token_hash=?", Long.class, "a".repeat(64));

        assertThrows(ApiValidationException.class,
                () -> auth.changePassword(second.token(), "Safe synthetic pass 29", "Safe synthetic pass 29"));
        auth.changePassword(second.token(), "Safe synthetic pass 29", "New synthetic pass 48");

        assertEquals(Boolean.FALSE, jdbc.queryForObject("SELECT must_change_password FROM app_user WHERE username_normalized=?", Boolean.class, username));
        assertEquals("PASSWORD_CHANGED", jdbc.queryForObject("SELECT end_reason FROM user_session WHERE id=?", String.class, otherSession));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM password_history WHERE user_id=(SELECT id FROM app_user WHERE username_normalized=?)", Integer.class, username));
        assertTrue(passwords.matches("New synthetic pass 48", jdbc.queryForObject("SELECT password_hash FROM app_user WHERE username_normalized=?", String.class, username)));
        assertThrows(ApiValidationException.class,
                () -> auth.changePassword(second.token(), "New synthetic pass 48", "Safe synthetic pass 29"));
    }

    @Test
    void reauthenticationStoresTimestampOnCurrentSession() {
        createUser();
        AuthService.LoginResult login = auth.login(username, "Safe synthetic pass 29", "test-agent");

        auth.reauthenticate(login.token(), "Safe synthetic pass 29");

        assertNotNull(jdbc.queryForObject("SELECT reauth_at FROM user_session WHERE id=?", java.sql.Timestamp.class,
                login.profile().sessionId()));
    }

    private void createUser() {
        username = "auth-test-" + UUID.randomUUID().toString().substring(0, 12);
        var now = java.sql.Timestamp.from(Instant.now());
        jdbc.update("""
                INSERT INTO app_user (public_id, username, username_normalized, full_name, password_hash, status,
                    must_change_password, password_changed_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, 'ACTIVE', FALSE, ?, ?, ?)
                """, UUID.randomUUID().toString(), username, username, "Synthetic Test User",
                passwords.hash("Safe synthetic pass 29"), now, now, now);
    }
}
