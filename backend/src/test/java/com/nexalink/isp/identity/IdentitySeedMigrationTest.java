package com.nexalink.isp.identity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class IdentitySeedMigrationTest {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void seedsSystemRolesPermissionsAndDefaultMappings() {
        assertThat(count("role")).isEqualTo(6);
        assertThat(count("permission")).isEqualTo(103);
        assertThat(count("role_permission")).isEqualTo(271);

        int ownerPermissionCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM role_permission rp
                JOIN role r ON r.id = rp.role_id
                WHERE r.name = 'ISP Owner'
                """, Integer.class);
        assertThat(ownerPermissionCount).isEqualTo(count("permission"));

        assertMapping("Cashier / Accountant", "payment.create", "ALL");
        assertMapping("Cashier / Accountant", "payment.reverse.request", "ALL");
        assertMapping("Installation Technician", "installation.complete", "ASSIGNED");
        assertMapping("Network Technician", "incident.resolve", "ASSIGNED");
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM role
                WHERE is_system = TRUE AND is_protected = TRUE AND name = 'ISP Owner'
                """, Integer.class)).isEqualTo(1);
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private void assertMapping(String role, String permission, String scope) {
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM role_permission rp
                JOIN role r ON r.id = rp.role_id
                JOIN permission p ON p.id = rp.permission_id
                WHERE r.name = ? AND p.code = ? AND rp.data_scope = ?
                """, Integer.class, role, permission, scope)).isEqualTo(1);
    }
}
