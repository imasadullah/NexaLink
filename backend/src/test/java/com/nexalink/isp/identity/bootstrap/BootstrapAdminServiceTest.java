package com.nexalink.isp.identity.bootstrap;

import com.nexalink.isp.identity.PasswordHasher;
import com.nexalink.isp.common.application.NumberAllocationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;
import java.sql.Timestamp;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class BootstrapAdminServiceTest {
    @Autowired BootstrapAdminService bootstrap;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordHasher passwords;
    @Autowired NumberAllocationService numbers;
    private Long ownerId;
    private String businessPublicId;
    private List<SystemSettingSnapshot> originalSystemSettings;

    @BeforeEach
    void captureSystemSettings() {
        originalSystemSettings = jdbc.query("SELECT public_id,setting_key,setting_value,value_type,created_at,updated_at FROM system_setting "
                        + "WHERE setting_key LIKE 'session.%' OR setting_key LIKE 'security.%' OR setting_key LIKE 'system.%' "
                        + "OR setting_key LIKE 'audit.%' OR setting_key LIKE 'idempotency.%' OR setting_key LIKE 'license.%'",
                (rs, row) -> new SystemSettingSnapshot(rs.getString("public_id"), rs.getString("setting_key"),
                        rs.getString("setting_value"), rs.getString("value_type"), rs.getTimestamp("created_at"),
                        rs.getTimestamp("updated_at")));
    }

    @AfterEach
    void cleanup() {
        if (ownerId != null) {
            jdbc.update("DELETE FROM audit_log WHERE entity_id=?", businessPublicId);
            jdbc.update("DELETE FROM credential_reset WHERE user_id=?", ownerId);
            jdbc.update("DELETE FROM user_role WHERE user_id=?", ownerId);
            jdbc.update("DELETE FROM app_user WHERE id=?", ownerId);
            jdbc.update("DELETE FROM business WHERE public_id=?", businessPublicId);
        }
        jdbc.update("DELETE FROM number_sequence WHERE sequence_key IN "
                + "('customer','connection','employee','invoice','receipt','credit_note','refund',"
                + "'installation','complaint','incident','inventory_item')");
        jdbc.update("DELETE FROM business_setting WHERE setting_key LIKE 'business.%' OR setting_key LIKE 'billing.%' "
                + "OR setting_key LIKE 'payments.%' OR setting_key LIKE 'receipt.%' OR setting_key LIKE 'attachments.%' "
                + "OR setting_key LIKE 'communication.%' OR setting_key LIKE 'inventory.%' OR setting_key LIKE 'backup.%' "
                + "OR setting_key LIKE 'ui.%'");
        jdbc.update("DELETE FROM system_setting WHERE setting_key LIKE 'session.%' OR setting_key LIKE 'security.%' "
                + "OR setting_key LIKE 'system.%' OR setting_key LIKE 'audit.%' OR setting_key LIKE 'idempotency.%' "
                + "OR setting_key LIKE 'license.%'");
        for (SystemSettingSnapshot setting : originalSystemSettings) {
            jdbc.update("INSERT INTO system_setting (public_id,setting_key,setting_value,value_type,created_at,updated_at) "
                            + "VALUES (?,?,?,?,?,?)", setting.publicId(), setting.key(), setting.value(), setting.type(),
                    setting.createdAt(), setting.updatedAt());
        }
    }

    @Test
    void provisionsSingleOwnerWithHashedRecoveryCodeAndAuditsWithoutSecrets() {
        var result = bootstrap.initialize("Synthetic ISP", "synthetic-owner", "Synthetic Owner", "test-os-user");
        ownerId = jdbc.queryForObject("SELECT id FROM app_user WHERE username_normalized='synthetic-owner'", Long.class);
        businessPublicId = jdbc.queryForObject("SELECT public_id FROM business", String.class);

        assertTrue(bootstrap.isInitialized());
        assertTrue(passwords.matches(result.initialPassword(), jdbc.queryForObject(
                "SELECT password_hash FROM app_user WHERE id=?", String.class, ownerId)));
        assertEquals(Boolean.TRUE, jdbc.queryForObject("SELECT must_change_password FROM app_user WHERE id=?", Boolean.class, ownerId));
        assertEquals("Asia/Karachi", jdbc.queryForObject("SELECT timezone FROM business", String.class));
        assertEquals("PKR", jdbc.queryForObject("SELECT currency FROM business", String.class));
        assertNotNull(jdbc.queryForObject("SELECT deployment_id FROM business", String.class));
        assertNotNull(jdbc.queryForObject("SELECT initialized_at FROM business", java.sql.Timestamp.class));
        assertEquals("ISP Owner", jdbc.queryForObject("""
                SELECT r.name FROM role r JOIN user_role ur ON ur.role_id=r.id WHERE ur.user_id=?
                """, String.class, ownerId));
        String recoveryHash = jdbc.queryForObject("SELECT token_hash FROM credential_reset WHERE user_id=?", String.class, ownerId);
        assertNotEquals(result.recoveryCode(), recoveryHash);
        assertEquals(64, recoveryHash.length());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE action='SYSTEM_PROVISIONED' " +
                "AND entity_id=? AND summary LIKE '%test-os-user%'", Integer.class, businessPublicId));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE entity_id=? " +
                "AND (summary LIKE ? OR summary LIKE ? OR COALESCE(details, '') LIKE ?)", Integer.class,
                businessPublicId, "%" + result.initialPassword() + "%", "%" + result.recoveryCode() + "%",
                "%" + result.initialPassword() + "%"));
        assertThrows(IllegalStateException.class,
                () -> bootstrap.initialize("Other ISP", "other-owner", "Other Owner", "test-os-user"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM business", Integer.class));
        Map<String, String> expectedSequences = Map.ofEntries(Map.entry("customer", "CUS-/6"), Map.entry("connection", "CON-/6"),
                Map.entry("employee", "EMP-/4"), Map.entry("invoice", "INV-/7"),
                Map.entry("receipt", "RCT-/7"), Map.entry("credit_note", "CRN-/6"),
                Map.entry("refund", "RFD-/6"), Map.entry("installation", "INS-/6"),
                Map.entry("complaint", "CMP-/6"), Map.entry("incident", "INC-/6"),
                Map.entry("inventory_item", "ITM-/5"));
        assertEquals(expectedSequences.size(), jdbc.queryForObject("SELECT COUNT(*) FROM number_sequence WHERE "
                + "sequence_key IN ('customer','connection','employee','invoice','receipt','credit_note','refund',"
                + "'installation','complaint','incident','inventory_item')", Integer.class));
        expectedSequences.forEach((key, format) -> {
            String[] parts = format.split("/");
            var sequence = jdbc.queryForMap("SELECT prefix, padding, next_value, reset_policy "
                    + "FROM number_sequence WHERE sequence_key=?", key);
            assertEquals(parts[0], sequence.get("prefix"), key);
            assertEquals(Integer.parseInt(parts[1]), ((Number) sequence.get("padding")).intValue(), key);
            assertEquals(1L, ((Number) sequence.get("next_value")).longValue(), key);
            assertEquals("NONE", sequence.get("reset_policy"), key);
        });
        assertEquals("CUS-000001", numbers.allocate("customer"));
        assertEquals(2L, jdbc.queryForObject("SELECT next_value FROM number_sequence WHERE sequence_key='customer'", Long.class));
        assertDefaultSettings("business_setting", Map.ofEntries(
                Map.entry("business.timezone", "Asia/Karachi"), Map.entry("business.currency", "PKR"),
                Map.entry("billing.day_of_month", "1"), Map.entry("billing.due_offset_days", "9"),
                Map.entry("billing.prorate_first_period", "true"), Map.entry("billing.package_change_mode", "NEXT_PERIOD"),
                Map.entry("billing.suspended_billing", "NOT_BILLED"), Map.entry("billing.prices_include_tax", "false"),
                Map.entry("billing.late_fee_enabled", "false"), Map.entry("billing.late_fee_type", "FIXED"),
                Map.entry("billing.late_fee_value", "0"), Map.entry("billing.late_fee_grace_days", "0"),
                Map.entry("billing.auto_apply_credit", "true"), Map.entry("billing.max_catchup_periods", "3"),
                Map.entry("payments.max_backdate_days", "7"), Map.entry("payments.maker_checker_enabled", "false"),
                Map.entry("receipt.format", "A4"), Map.entry("receipt.language", "EN"),
                Map.entry("attachments.max_size_mb_proof", "5"), Map.entry("attachments.max_size_mb_default", "10"),
                Map.entry("attachments.max_files_per_record", "10"), Map.entry("attachments.purge_delay_days", "35"),
                Map.entry("attachments.strip_gps_exif", "true"), Map.entry("communication.reminder_send_time", "09:00"),
                Map.entry("communication.retry_max_attempts", "5"),
                Map.entry("communication.retry_backoff_minutes", "[5,15,60,360,1440]"),
                Map.entry("communication.stuck_sending_minutes", "10"), Map.entry("inventory.allow_negative", "false"),
                Map.entry("backup.daily_time", "21:00"), Map.entry("backup.retention_daily_days", "30"),
                Map.entry("backup.retention_weekly_weeks", "4"), Map.entry("backup.retention_monthly_months", "12"),
                Map.entry("backup.external_warn_days", "7"), Map.entry("backup.external_critical_days", "30"),
                Map.entry("ui.default_page_size", "20")));
        assertDefaultSettings("system_setting", Map.ofEntries(
                Map.entry("session.idle_timeout_minutes", "10"), Map.entry("session.absolute_timeout_hours", "12"),
                Map.entry("session.reauth_window_minutes", "5"), Map.entry("security.password_min_length", "8"),
                Map.entry("security.password_history_count", "3"), Map.entry("security.lockout_max_attempts", "5"),
                Map.entry("security.lockout_minutes", "15"), Map.entry("system.disk_warn_percent", "15"),
                Map.entry("system.disk_critical_percent", "5"), Map.entry("audit.notification_log_retention_months", "24"),
                Map.entry("idempotency.retention_days", "7"), Map.entry("license.grace_days", "14")));
    }

    private void assertDefaultSettings(String table, Map<String, String> expected) {
        assertEquals(expected.size(), jdbc.queryForObject("SELECT COUNT(*) FROM " + table
                + " WHERE setting_key IN (" + "?" + ",?".repeat(expected.size() - 1) + ")", Integer.class,
                expected.keySet().toArray()));
        expected.forEach((key, value) -> {
            var setting = jdbc.queryForMap("SELECT setting_value, value_type FROM " + table + " WHERE setting_key=?", key);
            assertEquals(value, setting.get("setting_value"), key);
            assertEquals(expectedType(key), setting.get("value_type"), key);
        });
    }

    private String expectedType(String key) {
        return switch (key) {
            case "business.timezone", "business.currency", "billing.package_change_mode",
                    "billing.suspended_billing", "billing.late_fee_type", "receipt.format", "receipt.language" -> "STRING";
            case "billing.late_fee_value" -> "DECIMAL";
            case "communication.reminder_send_time", "backup.daily_time" -> "TIME";
            case "communication.retry_backoff_minutes" -> "JSON";
            case "billing.prorate_first_period", "billing.prices_include_tax", "billing.late_fee_enabled",
                    "billing.auto_apply_credit", "payments.maker_checker_enabled", "attachments.strip_gps_exif",
                    "inventory.allow_negative" -> "BOOL";
            default -> "INT";
        };
    }

    private record SystemSettingSnapshot(String publicId, String key, String value, String type,
                                         Timestamp createdAt, Timestamp updatedAt) { }
}
