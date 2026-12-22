package com.nexalink.isp.identity.application;

import com.nexalink.isp.identity.PasswordHasher;
import com.nexalink.isp.identity.PasswordPolicy;
import com.nexalink.isp.audit.AuditService;
import com.nexalink.isp.common.api.ApiErrorResponse;
import com.nexalink.isp.common.api.ApiValidationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {
    private static final int DEFAULT_LOCKOUT_MAX_ATTEMPTS = 5;
    private static final int DEFAULT_LOCKOUT_MINUTES = 15;
    private static final int DEFAULT_IDLE_TIMEOUT_MINUTES = 10;
    private static final int DEFAULT_ABSOLUTE_TIMEOUT_HOURS = 12;
    private static final int DEFAULT_REAUTH_WINDOW_MINUTES = 5;
    private static final String DUMMY_HASH = "$2a$12$Qw9s3YgkQtbNnRYOqV/qOeP4xBje5c.SGrcw5RdNUk7f5QxWkXWQe";

    private final JdbcTemplate jdbc;
    private final PasswordHasher passwords;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final PasswordPolicy passwordPolicy = new PasswordPolicy();
    private final AuditService audit;
    private final PermissionCache permissionCache;

    public AuthService(JdbcTemplate jdbc, PasswordHasher passwords, Clock clock, AuditService audit,
                       PermissionCache permissionCache) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.clock = clock;
        this.audit = audit;
        this.permissionCache = permissionCache;
    }

    @Transactional(noRollbackFor = AuthException.class)
    public LoginResult login(String username, String password, String userAgent) {
        if (username == null || username.isBlank()) {
            throw validation("username", "REQUIRED", "Username is required.");
        }
        if (username.trim().length() > 32) {
            throw validation("username", "INVALID_VALUE", "Username must be no longer than 32 characters.");
        }
        if (password == null || password.isEmpty()) {
            throw validation("password", "REQUIRED", "Password is required.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw validation("password", "INVALID_VALUE", "Password must be no longer than 72 UTF-8 bytes.");
        }
        Instant now = clock.instant();
        String normalized = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        // Serialize login attempts across accounts so concurrent successes cannot both
        // leave an active session on the shared laptop.
        jdbc.query("SELECT id FROM app_user ORDER BY id LIMIT 1 FOR UPDATE", (rs, row) -> rs.getLong(1));
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT u.id, u.public_id, u.username, u.full_name, u.password_hash, u.status, u.must_change_password,
                       u.failed_attempts, u.locked_until, u.consecutive_lockouts, u.employee_id,
                       e.public_id AS employee_public_id, u.role_version
                FROM app_user u LEFT JOIN employee e ON e.id=u.employee_id
                WHERE u.username_normalized = ? FOR UPDATE
                """, normalized);
        if (rows.isEmpty()) {
            passwords.matches(password, DUMMY_HASH);
            recordLogin(normalized, null, "FAILURE", "INVALID_CREDENTIALS", null, now);
            throw AuthException.invalidCredentials();
        }
        Map<String, Object> user = rows.getFirst();
        long userId = ((Number) user.get("id")).longValue();
        Instant lockedUntil = instant(user.get("locked_until"));
        if (lockedUntil != null && lockedUntil.isAfter(now)) {
            recordLogin(normalized, userId, "FAILURE", "LOCKED", null, now);
            throw AuthException.locked(lockedUntil);
        }
        if (!"ACTIVE".equals(user.get("status"))) {
            if (!passwords.matches(password, (String) user.get("password_hash"))) {
                recordLogin(normalized, userId, "FAILURE", "INVALID_CREDENTIALS", null, now);
                throw AuthException.invalidCredentials();
            }
            recordLogin(normalized, userId, "FAILURE", "INACTIVE", null, now);
            throw AuthException.inactive();
        }
        int failedAttempts = ((Number) user.get("failed_attempts")).intValue();
        if (lockedUntil != null) {
            failedAttempts = 0;
            jdbc.update("UPDATE app_user SET failed_attempts=0, locked_until=NULL WHERE id=?", userId);
        }
        if (!passwords.matches(password, (String) user.get("password_hash"))) {
            int failures = failedAttempts + 1;
            int maxAttempts = systemSettingInt("security.lockout_max_attempts", DEFAULT_LOCKOUT_MAX_ATTEMPTS, 3, 10);
            int lockoutCount = ((Number) user.get("consecutive_lockouts")).intValue();
            int baseMinutes = systemSettingInt("security.lockout_minutes", DEFAULT_LOCKOUT_MINUTES, 5, 120);
            Instant newLock = failures >= maxAttempts
                    ? now.plus(Duration.ofMinutes(lockoutDurationMinutes(baseMinutes, lockoutCount))) : null;
            jdbc.update("UPDATE app_user SET failed_attempts=?, locked_until=?, consecutive_lockouts=consecutive_lockouts+?, updated_at=? WHERE id=?",
                    failures, newLock == null ? null : java.sql.Timestamp.from(newLock), newLock == null ? 0 : 1,
                    java.sql.Timestamp.from(now), userId);
            recordLogin(normalized, userId, "FAILURE", newLock == null ? "INVALID_CREDENTIALS" : "LOCKOUT", null, now);
            if (newLock != null) throw AuthException.locked(newLock);
            throw AuthException.invalidCredentials();
        }

        List<Map<String, Object>> supersededSessions = jdbc.queryForList("""
                SELECT s.id, u.id AS user_id, u.username
                FROM user_session s JOIN app_user u ON u.id = s.user_id
                WHERE s.ended_at IS NULL
                """);
        for (Map<String, Object> superseded : supersededSessions) {
            recordLogin((String) superseded.get("username"),
                    ((Number) superseded.get("user_id")).longValue(), "SUPERSEDED", "SUPERSEDED",
                    ((Number) superseded.get("id")).longValue(), now);
        }
        // The incoming cookie is covered by this laptop-wide active-session termination,
        // including when it belongs to a different account.
        jdbc.update("UPDATE user_session SET ended_at = ?, end_reason = 'SUPERSEDED' WHERE ended_at IS NULL",
                java.sql.Timestamp.from(now));
        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        String hash = sha256(token);
        String sessionPublicId = UUID.randomUUID().toString();
        Instant absoluteExpires = now.plus(absoluteTimeout());
        Instant idleExpires = min(now.plus(idleTimeout()), absoluteExpires);
        jdbc.update("""
                INSERT INTO user_session (public_id, token_hash, user_id, created_at, last_activity_at, idle_expires_at,
                    absolute_expires_at, user_agent) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, sessionPublicId, hash, userId, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now),
                java.sql.Timestamp.from(idleExpires), java.sql.Timestamp.from(absoluteExpires),
                userAgent == null ? null : userAgent.substring(0, Math.min(userAgent.length(), 300)));
        Long sessionId = jdbc.queryForObject("SELECT id FROM user_session WHERE token_hash = ?", Long.class, hash);
        jdbc.update("UPDATE app_user SET failed_attempts=0, locked_until=NULL, consecutive_lockouts=0, last_login_at=?, updated_at=? WHERE id=?",
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(now), userId);
        recordLogin(normalized, userId, "SUCCESS", null, sessionId, now);
        return new LoginResult(token, profile(user, idleExpires, absoluteExpires));
    }

    @Transactional
    public void logout(String token) {
        if (token == null || token.isBlank()) return;
        Instant now = clock.instant();
        List<Long> ids = jdbc.query("SELECT id FROM user_session WHERE token_hash = ? AND ended_at IS NULL",
                (rs, row) -> rs.getLong(1), sha256(token));
        if (!ids.isEmpty()) {
            List<Map<String, Object>> userRows = jdbc.queryForList("SELECT u.id, u.username FROM app_user u " +
                    "JOIN user_session s ON s.user_id=u.id WHERE s.id=?", ids.getFirst());
            jdbc.update("UPDATE user_session SET ended_at = ?, end_reason = 'LOGOUT' WHERE id = ?",
                    java.sql.Timestamp.from(now), ids.getFirst());
            jdbc.update("INSERT INTO login_history (username_attempted, user_id, result, reason, session_id, occurred_at) " +
                            "SELECT username_normalized, id, 'LOGOUT', NULL, ?, ? FROM app_user WHERE id = " +
                            "(SELECT user_id FROM user_session WHERE id = ?)", ids.getFirst(), java.sql.Timestamp.from(now), ids.getFirst());
            if (!userRows.isEmpty()) {
                Map<String, Object> user = userRows.getFirst();
                audit.record(((Number) user.get("id")).longValue(), (String) user.get("username"),
                        "LOGOUT", "APP_USER", String.valueOf(user.get("id")), "User logged out", "SUCCESS");
            }
        }
    }

    @Transactional(noRollbackFor = AuthException.class)
    public Profile authenticate(String token, boolean touch) {
        if (token == null || token.isBlank()) throw AuthException.unauthenticated();
        Instant now = clock.instant();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT s.id AS session_id, s.user_id, s.created_at, s.last_activity_at, s.idle_expires_at,
                       s.absolute_expires_at, s.ended_at, s.end_reason, s.reauth_at, u.public_id, u.username, u.full_name,
                       u.must_change_password, u.employee_id, e.public_id AS employee_public_id, u.status, u.role_version
                FROM user_session s JOIN app_user u ON u.id = s.user_id
                LEFT JOIN employee e ON e.id=u.employee_id
                WHERE s.token_hash = ?
                """, sha256(token));
        if (rows.isEmpty()) throw AuthException.unauthenticated();
        Map<String, Object> row = rows.getFirst();
        if (row.get("ended_at") != null) {
            if ("SUPERSEDED".equals(row.get("end_reason"))) throw AuthException.superseded();
            throw AuthException.unauthenticated();
        }
        Instant idle = instant(row.get("idle_expires_at"));
        Instant absolute = instant(row.get("absolute_expires_at"));
        long sessionId = ((Number) row.get("session_id")).longValue();
        if (!"ACTIVE".equals(row.get("status")) || !idle.isAfter(now) || !absolute.isAfter(now)) {
            jdbc.update("UPDATE user_session SET ended_at = ?, end_reason = ? WHERE id = ?",
                    java.sql.Timestamp.from(now), "ACTIVE".equals(row.get("status")) ? "TIMEOUT" : "DEACTIVATED", sessionId);
            if ("ACTIVE".equals(row.get("status"))) {
                recordLogin((String) row.get("username"), ((Number) row.get("user_id")).longValue(),
                        "TIMEOUT", "TIMEOUT", sessionId, now);
            }
            throw AuthException.unauthenticated();
        }
        if (touch) {
            idle = min(now.plus(idleTimeout()), absolute);
            jdbc.update("UPDATE user_session SET last_activity_at = ?, idle_expires_at = ? WHERE id = ?",
                    java.sql.Timestamp.from(now), java.sql.Timestamp.from(idle), sessionId);
        }
        return profile(row, idle, absolute);
    }

    @Transactional(noRollbackFor = AuthException.class)
    public void changePassword(String token, String currentPassword, String newPassword) {
        validatePasswordByteLength("currentPassword", currentPassword);
        Instant now = clock.instant();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT s.id AS session_id, s.user_id, u.username, u.password_hash,
                       u.failed_attempts, u.locked_until, u.consecutive_lockouts
                FROM user_session s JOIN app_user u ON u.id=s.user_id
                WHERE s.token_hash=? AND s.ended_at IS NULL AND s.idle_expires_at>? AND s.absolute_expires_at>?
                  AND u.status='ACTIVE'
                FOR UPDATE
                """, sha256(token), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
        if (rows.isEmpty()) throw AuthException.unauthenticated();
        Map<String, Object> row = rows.getFirst();
        long sessionId = ((Number) row.get("session_id")).longValue();
        long userId = ((Number) row.get("user_id")).longValue();
        String currentHash = (String) row.get("password_hash");
        if (!passwords.matches(currentPassword, currentHash)) {
            throw recordPasswordFailure(row, now);
        }
        try {
            passwordPolicy.validate(newPassword, (String) row.get("username"),
                    systemSettingInt("security.password_min_length", 8, 8, 64));
        } catch (IllegalArgumentException exception) {
            throw validation("newPassword", "PASSWORD_POLICY", exception.getMessage());
        }
        List<String> recentHashes = jdbc.query("SELECT password_hash FROM password_history WHERE user_id=? ORDER BY changed_at DESC, id DESC LIMIT 2",
                (rs, n) -> rs.getString(1), userId);
        recentHashes.addFirst(currentHash);
        try {
            passwordPolicy.validateNotReused(newPassword, recentHashes, passwords::matches);
        } catch (IllegalArgumentException exception) {
            throw validation("newPassword", "PASSWORD_REUSED", exception.getMessage());
        }
        jdbc.update("INSERT INTO password_history (user_id, password_hash, changed_at) VALUES (?, ?, ?)",
                userId, currentHash, java.sql.Timestamp.from(now));
        jdbc.update("DELETE FROM password_history WHERE user_id=? AND id NOT IN " +
                "(SELECT id FROM (SELECT id FROM password_history WHERE user_id=? ORDER BY changed_at DESC, id DESC LIMIT 3) recent)", userId, userId);
        jdbc.update("UPDATE app_user SET password_hash=?, must_change_password=FALSE, password_changed_at=?, updated_at=?, version=version+1 WHERE id=?",
                passwords.hash(newPassword), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now), userId);
        jdbc.update("UPDATE user_session SET ended_at=?, end_reason='PASSWORD_CHANGED' WHERE user_id=? AND id<>? AND ended_at IS NULL",
                java.sql.Timestamp.from(now), userId, sessionId);
        jdbc.update("UPDATE user_session SET reauth_at=NULL WHERE id=?", sessionId);
        audit.record(userId, (String) row.get("username"), "PASSWORD_CHANGED", "APP_USER",
                String.valueOf(userId), "User changed password", "SUCCESS");
    }

    @Transactional(noRollbackFor = AuthException.class)
    public Instant reauthenticate(String token, String password) {
        validatePasswordByteLength("password", password);
        Instant now = clock.instant();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT s.id AS session_id, s.user_id, u.username, u.password_hash,
                       u.failed_attempts, u.locked_until, u.consecutive_lockouts
                FROM user_session s JOIN app_user u ON u.id=s.user_id
                WHERE s.token_hash=? AND s.ended_at IS NULL AND s.idle_expires_at>? AND s.absolute_expires_at>?
                  AND u.status='ACTIVE'
                FOR UPDATE
                """, sha256(token), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
        if (rows.isEmpty()) throw AuthException.unauthenticated();
        Map<String, Object> row = rows.getFirst();
        if (!passwords.matches(password, (String) row.get("password_hash"))) {
            throw recordPasswordFailure(row, now);
        }
        jdbc.update("UPDATE user_session SET reauth_at=? WHERE id=?", java.sql.Timestamp.from(now), row.get("session_id"));
        return now.plus(reauthWindow());
    }

    private AuthException recordPasswordFailure(Map<String, Object> user, Instant now) {
        long userId = ((Number) user.get("user_id")).longValue();
        long sessionId = ((Number) user.get("session_id")).longValue();
        int failures = ((Number) user.get("failed_attempts")).intValue() + 1;
        int maxAttempts = systemSettingInt("security.lockout_max_attempts", DEFAULT_LOCKOUT_MAX_ATTEMPTS, 3, 10);
        int lockoutCount = ((Number) user.get("consecutive_lockouts")).intValue();
        int baseMinutes = systemSettingInt("security.lockout_minutes", DEFAULT_LOCKOUT_MINUTES, 5, 120);
        Instant lockedUntil = failures >= maxAttempts
                ? now.plus(Duration.ofMinutes(lockoutDurationMinutes(baseMinutes, lockoutCount))) : null;
        jdbc.update("UPDATE app_user SET failed_attempts=?, locked_until=?, consecutive_lockouts=consecutive_lockouts+?, updated_at=? WHERE id=?",
                failures, lockedUntil == null ? null : java.sql.Timestamp.from(lockedUntil), lockedUntil == null ? 0 : 1,
                java.sql.Timestamp.from(now), userId);
        recordLogin((String) user.get("username"), userId, "FAILURE",
                lockedUntil == null ? "INVALID_CREDENTIALS" : "LOCKOUT", sessionId, now);
        if (lockedUntil != null) {
            jdbc.update("UPDATE user_session SET ended_at=?, end_reason='LOCKOUT' WHERE user_id=? AND ended_at IS NULL",
                    java.sql.Timestamp.from(now), userId);
            return AuthException.locked(lockedUntil);
        }
        return AuthException.invalidCredentials();
    }

    private static ApiValidationException validation(String field, String code, String message) {
        return new ApiValidationException(List.of(new ApiErrorResponse.FieldError(field, code, message)));
    }

    private static void validatePasswordByteLength(String field, String password) {
        if (password == null || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw validation(field, password == null ? "REQUIRED" : "INVALID_VALUE",
                    password == null ? "Password is required." : "Password must be no longer than 72 UTF-8 bytes.");
        }
    }

    private Profile profile(Map<String, Object> user, Instant idle, Instant absolute) {
        long userId;
        if (user.containsKey("user_id")) userId = ((Number) user.get("user_id")).longValue();
        else userId = ((Number) user.get("id")).longValue();
        List<String> roles = jdbc.query("SELECT r.name FROM user_role ur JOIN role r ON r.id=ur.role_id " +
                "WHERE ur.user_id=? AND r.active=TRUE ORDER BY r.name", (rs, n) -> rs.getString(1), userId);
        long roleVersion = ((Number) user.get("role_version")).longValue();
        List<Permission> permissions = permissionCache.get(userId, roleVersion, () -> jdbc.query("SELECT DISTINCT p.code, rp.data_scope FROM user_role ur " +
                        "JOIN role r ON r.id=ur.role_id AND r.active=TRUE JOIN role_permission rp ON rp.role_id=r.id " +
                        "JOIN permission p ON p.id=rp.permission_id WHERE ur.user_id=? ORDER BY p.code, rp.data_scope",
                (rs, n) -> new Permission(rs.getString(1), rs.getString(2)), userId));
        Instant reauthAt = instant(user.get("reauth_at"));
        boolean recentlyAuthenticated = reauthAt != null && !reauthAt.plus(reauthWindow()).isBefore(clock.instant());
        return new Profile((String) user.get("public_id"), (String) user.get("username"),
                (String) user.get("full_name"), (String) user.get("employee_public_id"),
                roles, permissions, Boolean.TRUE.equals(user.get("must_change_password")),
                recentlyAuthenticated,
                instant(user.get("created_at")), instant(user.get("last_activity_at")), idle, absolute);
    }

    private void recordLogin(String username, Long userId, String result, String reason, Long sessionId, Instant now) {
        jdbc.update("INSERT INTO login_history (username_attempted, user_id, result, reason, session_id, occurred_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?)", username.substring(0, Math.min(username.length(), 32)), userId,
                result, reason, sessionId, java.sql.Timestamp.from(now));
        String action = switch (result) {
            case "SUCCESS" -> "LOGIN_SUCCESS";
            case "LOGOUT" -> "LOGOUT";
            case "TIMEOUT" -> "SESSION_TIMEOUT";
            case "SUPERSEDED" -> "SESSION_SUPERSEDED";
            default -> "LOCKOUT".equals(reason) || "LOCKED".equals(reason) ? "LOGIN_LOCKOUT" : "LOGIN_FAILURE";
        };
        String summary = switch (action) {
            case "LOGIN_SUCCESS" -> "User logged in";
            case "LOGIN_LOCKOUT" -> "Login blocked by account lockout";
            case "SESSION_TIMEOUT" -> "User session timed out";
            case "SESSION_SUPERSEDED" -> "User session superseded";
            default -> "Login failed";
        };
        audit.record(userId, username, action, "APP_USER", userId == null ? null : String.valueOf(userId),
                summary, "SUCCESS".equals(result) ? "SUCCESS" : "FAILURE");
    }

    private int systemSettingInt(String key, int defaultValue, int minimum, int maximum) {
        List<String> values = jdbc.query("SELECT setting_value FROM system_setting WHERE setting_key=?",
                (rs, row) -> rs.getString(1), key);
        if (values.isEmpty()) return defaultValue;
        try {
            int value = Integer.parseInt(values.getFirst());
            return value >= minimum && value <= maximum ? value : defaultValue;
        } catch (NumberFormatException exception) {
            return defaultValue;
        }
    }

    private Duration idleTimeout() {
        return Duration.ofMinutes(systemSettingInt("session.idle_timeout_minutes",
                DEFAULT_IDLE_TIMEOUT_MINUTES, 5, 60));
    }

    private Duration absoluteTimeout() {
        return Duration.ofHours(systemSettingInt("session.absolute_timeout_hours",
                DEFAULT_ABSOLUTE_TIMEOUT_HOURS, 1, 24));
    }

    private Duration reauthWindow() {
        return Duration.ofMinutes(systemSettingInt("session.reauth_window_minutes",
                DEFAULT_REAUTH_WINDOW_MINUTES, 1, 15));
    }

    private static Instant min(Instant first, Instant second) {
        return first.isBefore(second) ? first : second;
    }

    private static int lockoutDurationMinutes(int baseMinutes, int consecutiveLockouts) {
        long minutes = baseMinutes;
        for (int lockout = 0; lockout < consecutiveLockouts && minutes < 240; lockout++) {
            minutes = Math.min(240, minutes * 2);
        }
        return (int) minutes;
    }

    private static Instant instant(Object value) {
        if (value == null) return null;
        if (value instanceof java.sql.Timestamp timestamp) return timestamp.toInstant();
        if (value instanceof java.time.LocalDateTime dateTime) return dateTime.toInstant(java.time.ZoneOffset.UTC);
        if (value instanceof Instant instant) return instant;
        throw new IllegalStateException("Unsupported database timestamp type");
    }

    private static String sha256(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception exception) { throw new IllegalStateException("SHA-256 unavailable", exception); }
    }

    public record LoginResult(String token, Profile profile) {}
    public record Profile(String id, String username, String fullName, String employeeId, List<String> roles,
                          List<Permission> permissions, boolean mustChangePassword, boolean recentlyAuthenticated,
                          Instant createdAt, Instant lastActivityAt, Instant idleExpiresAt, Instant absoluteExpiresAt) {}
    public record SessionView(Profile profile, long secondsRemaining) {}
}
