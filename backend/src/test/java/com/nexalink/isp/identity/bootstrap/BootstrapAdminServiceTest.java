package com.nexalink.isp.identity.bootstrap;

import com.nexalink.isp.identity.PasswordHasher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class BootstrapAdminServiceTest {
    @Autowired BootstrapAdminService bootstrap;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordHasher passwords;
    private Long ownerId;
    private String businessPublicId;

    @AfterEach
    void cleanup() {
        if (ownerId == null) return;
        jdbc.update("DELETE FROM audit_log WHERE entity_id=?", businessPublicId);
        jdbc.update("DELETE FROM credential_reset WHERE user_id=?", ownerId);
        jdbc.update("DELETE FROM user_role WHERE user_id=?", ownerId);
        jdbc.update("DELETE FROM app_user WHERE id=?", ownerId);
        jdbc.update("DELETE FROM business WHERE public_id=?", businessPublicId);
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
    }
}
