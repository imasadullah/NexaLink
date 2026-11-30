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
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

@Service
public class BootstrapAdminService {
    private static final List<SequenceSeed> SEQUENCES = List.of(
            new SequenceSeed("customer", "CUS-", 6),
            new SequenceSeed("connection", "CON-", 6),
            new SequenceSeed("employee", "EMP-", 4),
            new SequenceSeed("invoice", "INV-", 7),
            new SequenceSeed("receipt", "RCT-", 7),
            new SequenceSeed("credit_note", "CRN-", 6),
            new SequenceSeed("refund", "RFD-", 6),
            new SequenceSeed("installation", "INS-", 6),
            new SequenceSeed("complaint", "CMP-", 6),
            new SequenceSeed("incident", "INC-", 6),
            new SequenceSeed("inventory_item", "ITM-", 5));
    private static final List<SettingSeed> BUSINESS_SETTINGS = List.of(
            setting("business.timezone", "Asia/Karachi", "STRING"),
            setting("business.currency", "PKR", "STRING"),
            setting("billing.day_of_month", "1", "INT"),
            setting("billing.due_offset_days", "9", "INT"),
            setting("billing.prorate_first_period", "true", "BOOL"),
            setting("billing.package_change_mode", "NEXT_PERIOD", "STRING"),
            setting("billing.suspended_billing", "NOT_BILLED", "STRING"),
            setting("billing.prices_include_tax", "false", "BOOL"),
            setting("billing.late_fee_enabled", "false", "BOOL"),
            setting("billing.late_fee_type", "FIXED", "STRING"),
            setting("billing.late_fee_value", "0", "DECIMAL"),
            setting("billing.late_fee_grace_days", "0", "INT"),
            setting("billing.auto_apply_credit", "true", "BOOL"),
            setting("billing.max_catchup_periods", "3", "INT"),
            setting("payments.max_backdate_days", "7", "INT"),
            setting("payments.maker_checker_enabled", "false", "BOOL"),
            setting("receipt.format", "A4", "STRING"),
            setting("receipt.language", "EN", "STRING"),
            setting("attachments.max_size_mb_proof", "5", "INT"),
            setting("attachments.max_size_mb_default", "10", "INT"),
            setting("attachments.max_files_per_record", "10", "INT"),
            setting("attachments.purge_delay_days", "35", "INT"),
            setting("attachments.strip_gps_exif", "true", "BOOL"),
            setting("communication.reminder_send_time", "09:00", "TIME"),
            setting("communication.retry_max_attempts", "5", "INT"),
            setting("communication.retry_backoff_minutes", "[5,15,60,360,1440]", "JSON"),
            setting("communication.stuck_sending_minutes", "10", "INT"),
            setting("inventory.allow_negative", "false", "BOOL"),
            setting("backup.daily_time", "21:00", "TIME"),
            setting("backup.retention_daily_days", "30", "INT"),
            setting("backup.retention_weekly_weeks", "4", "INT"),
            setting("backup.retention_monthly_months", "12", "INT"),
            setting("backup.external_warn_days", "7", "INT"),
            setting("backup.external_critical_days", "30", "INT"),
            setting("ui.default_page_size", "20", "INT"));
    private static final List<SettingSeed> SYSTEM_SETTINGS = List.of(
            setting("session.idle_timeout_minutes", "10", "INT"),
            setting("session.absolute_timeout_hours", "12", "INT"),
            setting("session.reauth_window_minutes", "5", "INT"),
            setting("security.password_min_length", "8", "INT"),
            setting("security.password_history_count", "3", "INT"),
            setting("security.lockout_max_attempts", "5", "INT"),
            setting("security.lockout_minutes", "15", "INT"),
            setting("system.disk_warn_percent", "15", "INT"),
            setting("system.disk_critical_percent", "5", "INT"),
            setting("audit.notification_log_retention_months", "24", "INT"),
            setting("idempotency.retention_days", "7", "INT"),
            setting("license.grace_days", "14", "INT"));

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
        seedSequences();
        seedSettings(BUSINESS_SETTINGS, "business_setting", now);
        seedSettings(SYSTEM_SETTINGS, "system_setting", now);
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

    private void seedSequences() {
        for (SequenceSeed seed : SEQUENCES) {
            jdbc.update("""
                    INSERT IGNORE INTO number_sequence
                        (sequence_key, prefix, padding, next_value, reset_policy, version)
                    VALUES (?, ?, ?, 1, 'NONE', 0)
                    """, seed.key(), seed.prefix(), seed.padding());
        }
    }

    private void seedSettings(List<SettingSeed> settings, String table, Timestamp now) {
        for (SettingSeed setting : settings) {
            jdbc.update("INSERT IGNORE INTO " + table + " "
                            + "(public_id, setting_key, setting_value, value_type, created_at, updated_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?)",
                    UUID.randomUUID().toString(), setting.key(), setting.value(), setting.type(), now, now);
        }
    }

    private static SettingSeed setting(String key, String value, String type) {
        return new SettingSeed(key, value, type);
    }

    private record SequenceSeed(String key, String prefix, int padding) { }
    private record SettingSeed(String key, String value, String type) { }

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
