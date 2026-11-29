package com.nexalink.isp.identity.bootstrap;

import com.nexalink.isp.audit.AuditService;
import com.nexalink.isp.identity.PasswordHasher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.sql.Timestamp;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

@Service
public class BootstrapAdminService {
    private final JdbcTemplate jdbc;
    private final PasswordHasher passwords;
    private final AuditService audit;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public BootstrapAdminService(JdbcTemplate jdbc, PasswordHasher passwords, AuditService audit, Clock clock) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.audit = audit;
        this.clock = clock;
    }

    public boolean isInitialized() {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM business)", Boolean.class));
    }

    @Transactional
    public BootstrapCredentials initialize(String businessName, String username, String fullName, String osUser) {
        if (isInitialized()) {
            throw new IllegalStateException("NexaLink is already initialized; bootstrap-admin made no changes.");
        }
        String cleanBusinessName = required(businessName, "Business name", 200);
        String cleanUsername = required(username, "Username", 32);
        String normalizedUsername = cleanUsername.toLowerCase(Locale.ROOT);
        String cleanFullName = required(fullName, "Full name", 100);
        String password = randomSecret(32);
        String recoveryCode = "RC-" + randomSecret(24);
        Timestamp now = Timestamp.from(clock.instant());
        String businessPublicId = UUID.randomUUID().toString();
        String deploymentId = UUID.randomUUID().toString();

        jdbc.update("""
                INSERT INTO business (public_id, name, timezone, currency, deployment_id, initialized_at,
                    created_at, updated_at)
                VALUES (?, ?, 'Asia/Karachi', 'PKR', ?, ?, ?, ?)
                """, businessPublicId, cleanBusinessName, deploymentId, now, now, now);
        KeyHolder userKey = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement("""
                INSERT INTO app_user (public_id, username, username_normalized, full_name, password_hash,
                    status, must_change_password, password_changed_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, 'ACTIVE', TRUE, ?, ?, ?)
                """, java.sql.Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, UUID.randomUUID().toString());
            statement.setString(2, cleanUsername);
            statement.setString(3, normalizedUsername);
            statement.setString(4, cleanFullName);
            statement.setString(5, passwords.hash(password));
            statement.setTimestamp(6, now);
            statement.setTimestamp(7, now);
            statement.setTimestamp(8, now);
            return statement;
        }, userKey);
        long userId = userKey.getKey().longValue();
        long ownerRoleId = jdbc.queryForObject("SELECT id FROM role WHERE name='ISP Owner' AND active=TRUE", Long.class);
        jdbc.update("INSERT INTO user_role (user_id, role_id, assigned_at) VALUES (?, ?, ?)", userId, ownerRoleId, now);
        jdbc.update("""
                INSERT INTO credential_reset (user_id, reset_type, token_hash, issued_at)
                VALUES (?, 'RECOVERY_CODE', ?, ?)
                """, userId, sha256(recoveryCode), now);
        audit.record(null, null, "SYSTEM_PROVISIONED", "BUSINESS", businessPublicId,
                "Initial business and Owner account provisioned by OS user " + safeOsUser(osUser), "SUCCESS");
        return new BootstrapCredentials(cleanUsername, password, recoveryCode);
    }

    private String randomSecret(int bytes) {
        byte[] value = new byte[bytes];
        random.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private static String sha256(String value) {
        try {
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static String required(String value, String label, int maxLength) {
        String cleaned = value == null ? "" : value.trim();
        if (cleaned.isEmpty() || cleaned.length() > maxLength) {
            throw new IllegalArgumentException(label + " is required and must be at most " + maxLength + " characters.");
        }
        return cleaned;
    }

    private static String safeOsUser(String value) {
        return value == null || value.isBlank() ? "unknown" : value.replaceAll("[\\r\\n\\t]", " ");
    }

    public record BootstrapCredentials(String username, String initialPassword, String recoveryCode) { }
}
