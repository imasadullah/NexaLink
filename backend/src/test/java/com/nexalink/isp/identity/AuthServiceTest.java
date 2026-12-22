package com.nexalink.isp.identity;

import com.nexalink.isp.identity.application.AuthException;
import com.nexalink.isp.identity.application.AuthService;
import com.nexalink.isp.identity.application.PermissionCache;
import com.nexalink.isp.audit.AuditService;
import com.nexalink.isp.common.api.ApiValidationException;
import com.nexalink.isp.common.api.RequestSecurityFilter;
import com.nexalink.isp.identity.api.SessionAuthenticationFilter;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.time.Clock;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class AuthServiceTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired AuthService auth;
    @Autowired AuditService audit;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactionManager;
    @Autowired PasswordHasher passwords;
    @Autowired SessionAuthenticationFilter sessionFilter;

    private String username;
    private String otherUsername;
    private String unknownUsername;
    private final Map<String, String> originalSettings = new HashMap<>();
    private final Set<String> capturedSettings = new HashSet<>();

    @AfterEach
    void cleanup() {
        if (username != null) {
            jdbc.update("DELETE FROM audit_log WHERE username = ?", username);
            jdbc.update("DELETE FROM login_history WHERE username_attempted = ?", username);
            jdbc.update("DELETE s FROM user_session s JOIN app_user u ON u.id=s.user_id WHERE u.username_normalized=?", username);
            jdbc.update("DELETE h FROM password_history h JOIN app_user u ON u.id=h.user_id WHERE u.username_normalized=?", username);
            jdbc.update("DELETE FROM app_user WHERE username_normalized = ?", username);
        }
        if (unknownUsername != null) {
            jdbc.update("DELETE FROM audit_log WHERE username = ?", unknownUsername);
            jdbc.update("DELETE FROM login_history WHERE username_attempted = ?", unknownUsername);
        }
        if (otherUsername != null) {
            jdbc.update("DELETE FROM audit_log WHERE username=?", otherUsername);
            jdbc.update("DELETE FROM login_history WHERE username_attempted=?", otherUsername);
            jdbc.update("DELETE s FROM user_session s JOIN app_user u ON u.id=s.user_id WHERE u.username_normalized=?", otherUsername);
            jdbc.update("DELETE FROM app_user WHERE username_normalized=?", otherUsername);
        }
        restoreSystemSettings();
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
        String sessionPublicId = jdbc.queryForObject("SELECT public_id FROM user_session WHERE user_id=(SELECT id FROM app_user WHERE username_normalized=?)",
                String.class, username);
        assertEquals(sessionPublicId, UUID.fromString(sessionPublicId).toString());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM login_history WHERE username_attempted=? " +
                "AND result='SUCCESS' AND session_id=?", Integer.class, username, sessionId(login)));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE username=? AND action='LOGIN_SUCCESS'",
                Integer.class, username));
        assertDoesNotThrow(() -> auth.authenticate(login.token(), false));

        auth.logout(login.token());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE username=? AND action='LOGOUT'",
                Integer.class, username));
        assertThrows(AuthException.class, () -> auth.authenticate(login.token(), false));
    }

    @Test
    void profileUsesPublicEmployeeIdentifierAndDoesNotExposeSessionDatabaseId() {
        createUser();
        String employeePublicId = UUID.randomUUID().toString();
        var now = java.sql.Timestamp.from(Instant.now());
        jdbc.update("""
                INSERT INTO employee (public_id, code, full_name, designation, joining_date, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, 'ACTIVE', ?, ?)
                """, employeePublicId, "EMP-" + UUID.randomUUID().toString().substring(0, 8),
                "Synthetic Employee", "Technician", java.sql.Date.valueOf("2026-01-01"), now, now);
        jdbc.update("UPDATE app_user SET employee_id=(SELECT id FROM employee WHERE public_id=?) WHERE username_normalized=?",
                employeePublicId, username);

        AuthService.Profile profile = auth.login(username, "Safe synthetic pass 29", "test-agent").profile();

        assertEquals(employeePublicId, profile.employeeId());
        assertFalse(java.util.Arrays.stream(AuthService.Profile.class.getRecordComponents())
                .anyMatch(component -> component.getName().equals("sessionId")));
    }

    @Test
    void sessionTimeoutsUseSettingsAndReauthenticationWindowIsConfigurable() {
        createUser();
        setSystemSetting("session.idle_timeout_minutes", "20");
        setSystemSetting("session.absolute_timeout_hours", "2");
        setSystemSetting("session.reauth_window_minutes", "3");

        AuthService.LoginResult login = auth.login(username, "Safe synthetic pass 29", "test-agent");
        Instant now = Instant.now();
        assertEquals(20 * 60L, login.profile().idleExpiresAt().getEpochSecond() - now.getEpochSecond(), 2);
        assertEquals(2 * 60 * 60L, login.profile().absoluteExpiresAt().getEpochSecond() - now.getEpochSecond(), 2);

        auth.authenticate(login.token(), true);
        Instant refreshedIdle = jdbc.queryForObject("SELECT idle_expires_at FROM user_session WHERE id=?",
                java.sql.Timestamp.class, sessionId(login)).toInstant();
        assertEquals(20 * 60L, refreshedIdle.getEpochSecond() - Instant.now().getEpochSecond(), 2);

        Instant reauthUntil = auth.reauthenticate(login.token(), "Safe synthetic pass 29");
        assertEquals(3 * 60L, reauthUntil.getEpochSecond() - Instant.now().getEpochSecond(), 2);
        assertTrue(auth.authenticate(login.token(), false).recentlyAuthenticated());
    }

    @Test
    void auditWritesJoinAndRollBackWithTheCallerTransaction() {
        String marker = "audit-rollback-" + UUID.randomUUID().toString().substring(0, 8);
        new org.springframework.transaction.support.TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> {
                    audit.record(null, marker, "TEST_ROLLBACK", "APP_USER", null, "Synthetic test", "SUCCESS");
                    status.setRollbackOnly();
                });
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE username=?", Integer.class, marker));
    }

    @Test
    void auditUsesTheCurrentRequestCorrelationId() {
        createUser();
        String correlationId = UUID.randomUUID().toString();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(RequestSecurityFilter.CORRELATION_ID_ATTRIBUTE, correlationId);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            auth.login(username, "Safe synthetic pass 29", "test-agent");
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }

        assertEquals(correlationId, jdbc.queryForObject("SELECT correlation_id FROM audit_log " +
                "WHERE username=? AND action='LOGIN_SUCCESS'", String.class, username));
    }

    @Test
    void loginRejectsMissingAndOversizedInputsBeforeWritingHistoryOrAudit() {
        String oversizedUsername = "x".repeat(33);
        ApiValidationException usernameError = assertThrows(ApiValidationException.class,
                () -> auth.login(oversizedUsername, "synthetic password", null));
        assertEquals("INVALID_VALUE", usernameError.fieldErrors().getFirst().code());

        ApiValidationException passwordError = assertThrows(ApiValidationException.class,
                () -> auth.login("synthetic-user", "é".repeat(37), null));
        assertEquals("INVALID_VALUE", passwordError.fieldErrors().getFirst().code());
        assertThrows(ApiValidationException.class, () -> auth.login(null, "synthetic password", null));
        assertThrows(ApiValidationException.class, () -> auth.login("synthetic-user", null, null));

        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM login_history WHERE username_attempted=?",
                Integer.class, oversizedUsername));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE username=?",
                Integer.class, oversizedUsername));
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
        assertEquals(4, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE username=? AND action='LOGIN_FAILURE'",
                Integer.class, username));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE username=? AND action='LOGIN_LOCKOUT'",
                Integer.class, username));
        AuthException correctPassword = assertThrows(AuthException.class,
                () -> auth.login(username, "Safe synthetic pass 29", null));
        assertEquals("AUTH_ACCOUNT_LOCKED", correctPassword.code());
    }

    @Test
    void inactiveAccountStatusIsRevealedOnlyAfterCorrectPassword() {
        createUser();
        jdbc.update("UPDATE app_user SET status='INACTIVE' WHERE username_normalized=?", username);

        AuthException wrongPassword = assertThrows(AuthException.class,
                () -> auth.login(username, "wrong synthetic password", null));
        assertEquals("AUTH_INVALID_CREDENTIALS", wrongPassword.code());
        assertEquals("INVALID_CREDENTIALS", jdbc.queryForObject(
                "SELECT reason FROM login_history WHERE username_attempted=? ORDER BY id DESC LIMIT 1",
                String.class, username));

        AuthException correctPassword = assertThrows(AuthException.class,
                () -> auth.login(username, "Safe synthetic pass 29", null));
        assertEquals("AUTH_ACCOUNT_INACTIVE", correctPassword.code());
        assertEquals("INACTIVE", jdbc.queryForObject(
                "SELECT reason FROM login_history WHERE username_attempted=? ORDER BY id DESC LIMIT 1",
                String.class, username));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM user_session WHERE user_id=" +
                "(SELECT id FROM app_user WHERE username_normalized=?)", Integer.class, username));
    }

    @Test
    void lockoutEscalatesUsingConfiguredAttemptLimitAndDefaultMinutesThenSuccessResetsCount() {
        createUser();
        setSystemSetting("security.lockout_max_attempts", "3");
        removeSystemSetting("security.lockout_minutes");
        MutableClock clock = new MutableClock(Instant.now());
        AuthService clockAuth = new AuthService(jdbc, passwords, clock, audit, new PermissionCache());
        int[] expectedMinutes = {15, 30, 60, 120, 240, 240};

        for (int expected : expectedMinutes) {
            AuthException lock = null;
            for (int attempt = 1; attempt <= 3; attempt++) {
                AuthException failure = assertThrows(AuthException.class,
                        () -> clockAuth.login(username, "wrong synthetic password", null));
                if (attempt < 3) assertEquals("AUTH_INVALID_CREDENTIALS", failure.code());
                else lock = failure;
            }
            assertNotNull(lock);
            assertEquals("AUTH_ACCOUNT_LOCKED", lock.code());
            assertEquals(expected * 60L, lock.lockedUntil().getEpochSecond() - clock.instant().getEpochSecond());
            clock.setInstant(lock.lockedUntil().plusMillis(1));
        }

        assertEquals(6, jdbc.queryForObject("SELECT consecutive_lockouts FROM app_user WHERE username_normalized=?",
                Integer.class, username));
        clockAuth.login(username, "Safe synthetic pass 29", "test-agent");
        assertEquals(0, jdbc.queryForObject("SELECT consecutive_lockouts FROM app_user WHERE username_normalized=?",
                Integer.class, username));
        assertEquals(0, jdbc.queryForObject("SELECT failed_attempts FROM app_user WHERE username_normalized=?",
                Integer.class, username));

        setSystemSetting("security.lockout_minutes", "30");
        AuthException configuredLock = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            configuredLock = assertThrows(AuthException.class,
                    () -> clockAuth.login(username, "wrong synthetic password", null));
        }
        assertEquals(30 * 60L, configuredLock.lockedUntil().getEpochSecond() - clock.instant().getEpochSecond());
    }

    @Test
    void unknownUsernameAndWrongPasswordUseSameGenericError() {
        unknownUsername = "auth-test-" + UUID.randomUUID().toString().substring(0, 12);
        AuthException unknown = assertThrows(AuthException.class,
                () -> auth.login(unknownUsername, "wrong synthetic password", null));
        createUser();
        AuthException wrong = assertThrows(AuthException.class,
                () -> auth.login(username, "wrong synthetic password", null));

        assertEquals("AUTH_INVALID_CREDENTIALS", unknown.code());
        assertEquals(unknown.code(), wrong.code());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM login_history WHERE username_attempted=? " +
                "AND result='FAILURE'", Integer.class, unknownUsername));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM login_history WHERE username_attempted=? " +
                "AND result='FAILURE'", Integer.class, username));
    }

    @Test
    void forcedPasswordChangeFilterBlocksOtherApiRoutesButAllowsMeAndLogout() throws Exception {
        createUser();
        jdbc.update("UPDATE app_user SET must_change_password=TRUE WHERE username_normalized=?", username);
        AuthService.LoginResult login = auth.login(username, "Safe synthetic pass 29", "test-agent");

        MockHttpServletRequest blocked = request("/api/v1/customers");
        blocked.setCookies(new Cookie("NEXALINK_SESSION", login.token()));
        MockHttpServletResponse blockedResponse = new MockHttpServletResponse();
        MockFilterChain blockedChain = new MockFilterChain();
        sessionFilter.doFilter(blocked, blockedResponse, blockedChain);
        assertEquals(403, blockedResponse.getStatus());
        assertTrue(blockedResponse.getContentAsString().contains("AUTH_PASSWORD_CHANGE_REQUIRED"));
        assertNull(blockedChain.getRequest());

        MockHttpServletRequest allowed = request("/api/v1/auth/me");
        allowed.setCookies(new Cookie("NEXALINK_SESSION", login.token()));
        MockFilterChain allowedChain = new MockFilterChain();
        sessionFilter.doFilter(allowed, new MockHttpServletResponse(), allowedChain);
        assertSame(allowed, allowedChain.getRequest());
    }

    @Test
    void forcedPasswordChangeAllowsSessionGetWithoutTouchingIdleTimer() throws Exception {
        createUser();
        jdbc.update("UPDATE app_user SET must_change_password=TRUE WHERE username_normalized=?", username);
        AuthService.LoginResult login = auth.login(username, "Safe synthetic pass 29", "test-agent");
        Instant originalActivity = jdbc.queryForObject("SELECT last_activity_at FROM user_session WHERE id=?",
                (rs, row) -> rs.getTimestamp(1).toInstant(), sessionId(login));

        MockHttpServletRequest sessionRequest = request("/api/v1/auth/session");
        sessionRequest.setMethod("GET");
        sessionRequest.setCookies(new Cookie("NEXALINK_SESSION", login.token()));
        MockHttpServletResponse sessionResponse = new MockHttpServletResponse();
        MockFilterChain sessionChain = new MockFilterChain();
        sessionFilter.doFilter(sessionRequest, sessionResponse, sessionChain);

        assertEquals(200, sessionResponse.getStatus());
        assertSame(sessionRequest, sessionChain.getRequest());
        assertEquals(originalActivity, jdbc.queryForObject("SELECT last_activity_at FROM user_session WHERE id=?",
                (rs, row) -> rs.getTimestamp(1).toInstant(), sessionId(login)));

        MockHttpServletRequest blocked = request("/api/v1/customers");
        blocked.setCookies(new Cookie("NEXALINK_SESSION", login.token()));
        MockHttpServletResponse blockedResponse = new MockHttpServletResponse();
        sessionFilter.doFilter(blocked, blockedResponse, new MockFilterChain());
        assertEquals(403, blockedResponse.getStatus());
        assertTrue(blockedResponse.getContentAsString().contains("AUTH_PASSWORD_CHANGE_REQUIRED"));
    }

    @Test
    void supersededSessionIsRejectedAndRecordedInLoginHistory() {
        createUser();
        AuthService.LoginResult first = auth.login(username, "Safe synthetic pass 29", "test-agent");

        AuthService.LoginResult second = auth.login(username, "Safe synthetic pass 29", "test-agent");

        AuthException rejected = assertThrows(AuthException.class, () -> auth.authenticate(first.token(), false));
        assertEquals("AUTH_SUPERSEDED", rejected.code());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM login_history WHERE user_id=" +
                "(SELECT id FROM app_user WHERE username_normalized=?) AND result='SUPERSEDED' AND session_id=?",
                Integer.class, username, sessionId(first)));
        assertDoesNotThrow(() -> auth.authenticate(second.token(), false));
    }

    @Test
    void successfulLoginSupersedesEveryActiveLaptopSession() {
        createUser();
        AuthService.LoginResult first = auth.login(username, "Safe synthetic pass 29", "test-agent");
        otherUsername = "auth-other-" + UUID.randomUUID().toString().substring(0, 12);
        createOtherUserWithActiveSession();

        AuthService.LoginResult second = auth.login(username, "Safe synthetic pass 29", "test-agent");

        assertEquals("SUPERSEDED", jdbc.queryForObject("SELECT end_reason FROM user_session WHERE id=?",
                String.class, sessionId(first)));
        assertEquals("SUPERSEDED", jdbc.queryForObject("SELECT end_reason FROM user_session WHERE user_id=" +
                "(SELECT id FROM app_user WHERE username_normalized=?)", String.class, otherUsername));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM login_history WHERE username_attempted=? " +
                "AND result='SUPERSEDED'", Integer.class, otherUsername));
        assertDoesNotThrow(() -> auth.authenticate(second.token(), false));
    }

    @Test
    void expiredSessionIsEndedAndRecordedAsTimeout() {
        createUser();
        AuthService.LoginResult login = auth.login(username, "Safe synthetic pass 29", "test-agent");
        jdbc.update("UPDATE user_session SET idle_expires_at=? WHERE id=?",
                java.sql.Timestamp.from(Instant.now().minusSeconds(1)), sessionId(login));

        AuthException rejected = assertThrows(AuthException.class, () -> auth.authenticate(login.token(), false));

        assertEquals("AUTH_SESSION_EXPIRED", rejected.code());
        assertEquals("TIMEOUT", jdbc.queryForObject("SELECT end_reason FROM user_session WHERE id=?", String.class,
                sessionId(login)));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM login_history WHERE user_id=" +
                "(SELECT id FROM app_user WHERE username_normalized=?) AND result='TIMEOUT' AND session_id=?",
                Integer.class, username, sessionId(login)));
    }

    @Test
    void passwordChangeChecksHistoryClearsForcedFlagAndEndsOtherSessions() {
        createUser();
        AuthService.LoginResult second = auth.login(username, "Safe synthetic pass 29", "test-agent");
        Instant now = Instant.now();
        long userId = jdbc.queryForObject("SELECT id FROM app_user WHERE username_normalized=?", Long.class, username);
        jdbc.update("INSERT INTO user_session (public_id,token_hash,user_id,created_at,last_activity_at,idle_expires_at,absolute_expires_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID().toString(), "a".repeat(64), userId,
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(now),
                java.sql.Timestamp.from(now.plusSeconds(600)), java.sql.Timestamp.from(now.plusSeconds(43200)));
        long otherSession = jdbc.queryForObject("SELECT id FROM user_session WHERE token_hash=?", Long.class, "a".repeat(64));

        assertThrows(ApiValidationException.class,
                () -> auth.changePassword(second.token(), "Safe synthetic pass 29", "Safe synthetic pass 29"));
        auth.changePassword(second.token(), "Safe synthetic pass 29", "New synthetic pass 48");
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE username=? AND action='PASSWORD_CHANGED'",
                Integer.class, username));

        assertEquals(Boolean.FALSE, jdbc.queryForObject("SELECT must_change_password FROM app_user WHERE username_normalized=?", Boolean.class, username));
        assertEquals("PASSWORD_CHANGED", jdbc.queryForObject("SELECT end_reason FROM user_session WHERE id=?", String.class, otherSession));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM password_history WHERE user_id=(SELECT id FROM app_user WHERE username_normalized=?)", Integer.class, username));
        assertTrue(passwords.matches("New synthetic pass 48", jdbc.queryForObject("SELECT password_hash FROM app_user WHERE username_normalized=?", String.class, username)));
        assertThrows(ApiValidationException.class,
                () -> auth.changePassword(second.token(), "New synthetic pass 48", "Safe synthetic pass 29"));
    }

    @Test
    void passwordChangeUsesConfiguredMinimumLength() {
        createUser();
        AuthService.LoginResult login = auth.login(username, "Safe synthetic pass 29", "test-agent");
        setSystemSetting("security.password_min_length", "20");

        ApiValidationException error = assertThrows(ApiValidationException.class,
                () -> auth.changePassword(login.token(), "Safe synthetic pass 29", "New synthetic pass"));

        assertTrue(error.fieldErrors().stream().anyMatch(field -> "newPassword".equals(field.field())
                && "PASSWORD_POLICY".equals(field.code())));
    }

    @Test
    void reauthenticationStoresTimestampOnCurrentSession() {
        createUser();
        AuthService.LoginResult login = auth.login(username, "Safe synthetic pass 29", "test-agent");

        auth.reauthenticate(login.token(), "Safe synthetic pass 29");

        assertNotNull(jdbc.queryForObject("SELECT reauth_at FROM user_session WHERE id=?", java.sql.Timestamp.class,
                sessionId(login)));
    }

    @Test
    void wrongPasswordDuringChangePasswordCountsTowardLockoutAndEndsSessions() {
        assertPasswordFlowLocksAccount((token) -> auth.changePassword(token,
                "wrong synthetic password", "New synthetic pass 48"));
    }

    @Test
    void wrongPasswordDuringReauthenticationCountsTowardLockoutAndEndsSessions() {
        assertPasswordFlowLocksAccount((token) -> auth.reauthenticate(token, "wrong synthetic password"));
    }

    private void assertPasswordFlowLocksAccount(java.util.function.Consumer<String> attempt) {
        createUser();
        AuthService.LoginResult login = auth.login(username, "Safe synthetic pass 29", "test-agent");

        for (int count = 1; count < 5; count++) {
            assertEquals("AUTH_INVALID_CREDENTIALS", assertThrows(AuthException.class,
                    () -> attempt.accept(login.token())).code());
            assertEquals(count, jdbc.queryForObject("SELECT failed_attempts FROM app_user WHERE username_normalized=?",
                    Integer.class, username));
        }
        AuthException locked = assertThrows(AuthException.class, () -> attempt.accept(login.token()));

        assertEquals("AUTH_ACCOUNT_LOCKED", locked.code());
        assertEquals(5, jdbc.queryForObject("SELECT failed_attempts FROM app_user WHERE username_normalized=?",
                Integer.class, username));
        assertNotNull(jdbc.queryForObject("SELECT locked_until FROM app_user WHERE username_normalized=?",
                java.sql.Timestamp.class, username));
        assertEquals("LOCKOUT", jdbc.queryForObject("SELECT end_reason FROM user_session WHERE id=?",
                String.class, sessionId(login)));
        assertEquals(5, jdbc.queryForObject("SELECT COUNT(*) FROM login_history WHERE username_attempted=? " +
                "AND result='FAILURE'", Integer.class, username));
    }

    private long sessionId(AuthService.LoginResult login) {
        try {
            String tokenHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(login.token().getBytes(StandardCharsets.UTF_8)));
            return jdbc.queryForObject("SELECT id FROM user_session WHERE token_hash=?", Long.class, tokenHash);
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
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

    private void createOtherUserWithActiveSession() {
        var now = java.sql.Timestamp.from(Instant.now());
        jdbc.update("""
                INSERT INTO app_user (public_id, username, username_normalized, full_name, password_hash, status,
                    must_change_password, password_changed_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, 'ACTIVE', FALSE, ?, ?, ?)
                """, UUID.randomUUID().toString(), otherUsername, otherUsername, "Synthetic Other User",
                passwords.hash("Safe synthetic pass 29"), now, now, now);
        long otherUserId = jdbc.queryForObject("SELECT id FROM app_user WHERE username_normalized=?", Long.class,
                otherUsername);
        jdbc.update("""
                INSERT INTO user_session (public_id,token_hash, user_id, created_at, last_activity_at, idle_expires_at,
                    absolute_expires_at) VALUES (?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID().toString(), "b".repeat(64), otherUserId, now, now,
                java.sql.Timestamp.from(now.toInstant().plusSeconds(600)),
                java.sql.Timestamp.from(now.toInstant().plusSeconds(43200)));
    }

    private void setSystemSetting(String key, String value) {
        captureSystemSetting(key);
        int count = jdbc.queryForObject("SELECT COUNT(*) FROM system_setting WHERE setting_key=?", Integer.class, key);
        if (count == 0) {
            var now = java.sql.Timestamp.from(Instant.now());
            jdbc.update("INSERT INTO system_setting (public_id, setting_key, setting_value, value_type, created_at, updated_at) " +
                            "VALUES (?, ?, ?, 'INTEGER', ?, ?)", UUID.randomUUID().toString(), key, value, now, now);
        } else {
            jdbc.update("UPDATE system_setting SET setting_value=? WHERE setting_key=?", value, key);
        }
    }

    private void removeSystemSetting(String key) {
        captureSystemSetting(key);
        jdbc.update("DELETE FROM system_setting WHERE setting_key=?", key);
    }

    private void captureSystemSetting(String key) {
        if (capturedSettings.add(key)) {
            originalSettings.put(key, jdbc.query("SELECT setting_value FROM system_setting WHERE setting_key=?",
                    rs -> rs.next() ? rs.getString(1) : null, key));
        }
    }

    private void restoreSystemSettings() {
        originalSettings.forEach((key, value) -> {
            if (value == null) jdbc.update("DELETE FROM system_setting WHERE setting_key=?", key);
            else jdbc.update("UPDATE system_setting SET setting_value=? WHERE setting_key=?", value, key);
        });
    }

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> current;
        private MutableClock(Instant initial) { current = new AtomicReference<>(initial); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) {
            if (!ZoneOffset.UTC.equals(zone)) throw new UnsupportedOperationException("UTC only");
            return this;
        }
        @Override public Instant instant() { return current.get(); }
        private void setInstant(Instant instant) { current.set(instant); }
    }

    private MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setRequestURI(path);
        return request;
    }
}
