package com.nexalink.isp.identity.api;

import com.jayway.jsonpath.JsonPath;
import com.nexalink.isp.identity.PasswordHasher;
import com.nexalink.isp.identity.application.AuthService;
import com.nexalink.isp.identity.application.AuthException;
import com.nexalink.isp.identity.application.RoleAdministrationService;
import com.nexalink.isp.identity.application.UserAdministrationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import com.nexalink.isp.security.RequiresPermission;

import java.sql.Timestamp;
import java.time.Instant;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
@Import(RoleQueryControllerTest.PaymentPermissionProbe.class)
class RoleQueryControllerTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired RoleQueryController roles;
    @Autowired AuthService auth;
    @Autowired UserAdministrationService userAdministration;
    @Autowired RoleAdministrationService roleAdministration;
    @Autowired PasswordHasher passwords;
    @Autowired MockMvc mvc;
    @Autowired RequestMappingHandlerMapping mappings;
    private String username;
    private final java.util.List<String> createdRoleIds = new java.util.ArrayList<>();
    private final java.util.List<String> extraUsernames = new java.util.ArrayList<>();
    private final java.util.List<String> extraAuditEntityIds = new java.util.ArrayList<>();
    private final Map<String, SystemRoleSnapshot> systemRoleSnapshots = new HashMap<>();

    @AfterEach
    void cleanup() {
        for (String roleId : createdRoleIds) {
            Long rolePk = jdbc.query("SELECT id FROM role WHERE public_id=?", rs -> rs.next() ? rs.getLong(1) : null, roleId);
            if (rolePk != null) {
                jdbc.update("DELETE FROM user_role WHERE role_id=?", rolePk);
                jdbc.update("DELETE FROM role_permission WHERE role_id=?", rolePk);
                jdbc.update("DELETE FROM role WHERE id=?", rolePk);
            }
            jdbc.update("DELETE FROM audit_log WHERE entity_type='ROLE' AND entity_id=?", roleId);
        }
        if (username != null) {
            jdbc.update("DELETE FROM audit_log WHERE username=?", username);
            jdbc.update("DELETE FROM login_history WHERE username_attempted=?", username);
            jdbc.update("DELETE s FROM user_session s JOIN app_user u ON u.id=s.user_id WHERE u.username_normalized=?", username);
            jdbc.update("DELETE FROM user_role WHERE assigned_by=(SELECT id FROM app_user WHERE username_normalized=?)", username);
            jdbc.update("DELETE ur FROM user_role ur JOIN app_user u ON u.id=ur.user_id WHERE u.username_normalized=?", username);
            jdbc.update("DELETE FROM app_user WHERE username_normalized=?", username);
        }
        for (String extraUsername : extraUsernames) {
            jdbc.update("DELETE FROM audit_log WHERE username=?", extraUsername);
            jdbc.update("DELETE FROM login_history WHERE username_attempted=?", extraUsername);
            jdbc.update("DELETE s FROM user_session s JOIN app_user u ON u.id=s.user_id WHERE u.username_normalized=?", extraUsername);
            jdbc.update("DELETE ur FROM user_role ur JOIN app_user u ON u.id=ur.user_id WHERE u.username_normalized=?", extraUsername);
            jdbc.update("DELETE FROM app_user WHERE username_normalized=?", extraUsername);
        }
        for (String entityId : extraAuditEntityIds) jdbc.update("DELETE FROM audit_log WHERE entity_type IN ('ROLE','USER_SESSION') AND entity_id=?", entityId);
        systemRoleSnapshots.forEach((roleId, snapshot) -> {
            Long rolePk = jdbc.query("SELECT id FROM role WHERE public_id=?", rs -> rs.next() ? rs.getLong(1) : null, roleId);
            if (rolePk != null) {
                jdbc.update("DELETE FROM role_permission WHERE role_id=?", rolePk);
                for (RolePermissionState permission : snapshot.permissions()) {
                    jdbc.update("INSERT INTO role_permission (role_id,permission_id,data_scope) "
                                    + "SELECT ?,id,? FROM permission WHERE code=?", rolePk, permission.scope(), permission.code());
                }
            }
            jdbc.update("UPDATE role SET version=? WHERE public_id=?", snapshot.version(), roleId);
            snapshot.userRoleVersions().forEach((userId, version) ->
                    jdbc.update("UPDATE app_user SET role_version=? WHERE public_id=?", version, userId));
        });
    }

    @Test
    void listsSixDefaultsAndReturnsOwnerPermissionsScopesVersionAndUserCount() {
        var page = roles.list(0, 20, null);
        assertEquals(6, page.total());
        assertEquals(6, page.items().size());

        var owner = jdbc.queryForObject("SELECT public_id FROM role WHERE name='ISP Owner'", String.class);
        var detail = roles.get(owner);
        assertEquals(owner, detail.publicId());
        assertTrue(detail.systemRole());
        assertTrue(detail.active());
        assertTrue(detail.version() >= 0);
        assertTrue(detail.userCount() >= 0);
        assertTrue(detail.permissions().stream().anyMatch(permission -> permission.permissionCode().equals("user.view")));
        assertTrue(detail.permissions().stream().allMatch(permission -> permission.dataScope() != null));
        assertFalse(detail.publicId().matches("\\d+"));
    }

    @Test
    void seededDefaultRolePermissionsMatchDoc12Matrix() throws Exception {
        Path matrixPath = Path.of("..", "docs", "role-permission-matrix.md");
        if (!Files.exists(matrixPath)) matrixPath = Path.of("docs", "role-permission-matrix.md");
        Map<RolePermissionKey, String> expected = readDoc12Matrix(matrixPath);
        Map<RolePermissionKey, String> actual = new HashMap<>();
        jdbc.query("SELECT r.name,p.code,rp.data_scope FROM role r JOIN role_permission rp ON rp.role_id=r.id JOIN permission p ON p.id=rp.permission_id WHERE r.is_system=TRUE",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                    actual.put(new RolePermissionKey(rs.getString("name"), rs.getString("code")), rs.getString("data_scope"));
                });
        Map<RolePermissionKey, String> defaults = new HashMap<>();
        jdbc.query("SELECT r.name,p.code,d.data_scope FROM role r JOIN role_permission_default d ON d.role_id=r.id JOIN permission p ON p.id=d.permission_id WHERE r.is_system=TRUE",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                    defaults.put(new RolePermissionKey(rs.getString("name"), rs.getString("code")), rs.getString("data_scope"));
                });

        Set<String> expectedRoles = expected.keySet().stream().map(RolePermissionKey::role).collect(java.util.stream.Collectors.toSet());
        Set<String> actualRoles = new HashSet<>(jdbc.queryForList("SELECT name FROM role WHERE is_system=TRUE", String.class));
        java.util.List<String> differences = new java.util.ArrayList<>();
        if (!expectedRoles.equals(actualRoles)) differences.add("default roles expected=" + expectedRoles + ", seeded=" + actualRoles);
        expected.forEach((key, scope) -> {
            String seededScope = actual.get(key);
            if (seededScope == null) differences.add("missing seeded permission " + key);
            else if (!scope.equals(seededScope)) differences.add("scope mismatch " + key + ": DOC-12=" + scope + ", seed=" + seededScope);
        });
        actual.forEach((key, scope) -> {
            if (!expected.containsKey(key)) differences.add("unexpected seeded permission " + key + "=" + scope);
        });
        differences.sort(String::compareTo);
        assertTrue(differences.isEmpty(), () -> "DOC-12 and seeded role_permission differences: " + String.join("; ", differences));
        assertEquals(expected, defaults, "Reset-to-default mappings must match DOC-12.");
        assertEquals(6, expectedRoles.size(), "DOC-12 should contain six default roles.");
    }

    private static Map<RolePermissionKey, String> readDoc12Matrix(Path path) throws IOException {
        Map<RolePermissionKey, String> matrix = new HashMap<>();
        for (String line : Files.readAllLines(path)) {
            String[] cells = line.trim().split("\\|");
            if (cells.length < 8) continue;
            String code = cells[1].trim().replace("`", "");
            if (!code.matches("[a-z][a-z0-9_]*(?:\\.[a-z][a-z0-9_]*)+")) continue;
            String[] roles = {"ISP Owner", "Manager", "Installation Technician", "Network Technician", "Customer Support", "Cashier / Accountant"};
            for (int roleIndex = 0; roleIndex < roles.length; roleIndex++) {
                String marker = cells[roleIndex + 2].trim();
                // V describes limited capability; only A and C narrow the record data scope.
                String scope = switch (marker) {
                    case "✔", "V" -> "ALL";
                    case "A" -> "ASSIGNED";
                    case "C" -> "OWN_CREATED";
                    case "–" -> null;
                    default -> throw new IllegalStateException("Unknown DOC-12 matrix marker '" + marker + "' for " + code);
                };
                if (scope != null) {
                    RolePermissionKey key = new RolePermissionKey(roles[roleIndex], code);
                    if (matrix.put(key, scope) != null) throw new IllegalStateException("Duplicate DOC-12 matrix entry " + key);
                }
            }
        }
        return matrix;
    }

    private record RolePermissionKey(String role, String permission) {}
    private record SystemRoleSnapshot(int version, Map<String, Integer> userRoleVersions,
                                      List<RolePermissionState> permissions) {}
    private record RolePermissionState(String code, String scope) {}

    private SystemRoleSnapshot snapshotSystemRole(long rolePk) {
        int version = jdbc.queryForObject("SELECT version FROM role WHERE id=?", Integer.class, rolePk);
        Map<String, Integer> userVersions = new HashMap<>();
        jdbc.query("SELECT u.public_id,u.role_version FROM app_user u JOIN user_role ur ON ur.user_id=u.id WHERE ur.role_id=?",
                (rs, row) -> userVersions.put(rs.getString(1), rs.getInt(2)), rolePk);
        List<RolePermissionState> permissions = jdbc.query("SELECT p.code,rp.data_scope FROM role_permission rp "
                        + "JOIN permission p ON p.id=rp.permission_id WHERE rp.role_id=? ORDER BY p.code",
                (rs, row) -> new RolePermissionState(rs.getString(1), rs.getString(2)), rolePk);
        return new SystemRoleSnapshot(version, userVersions, permissions);
    }

    @RestController
    static class PaymentPermissionProbe {
        @GetMapping("/api/v1/test/payment-create")
        @RequiresPermission("payment.create")
        Map<String, Boolean> check() { return Map.of("allowed", true); }
    }

    @Test
    void unknownPublicIdReturnsStandard404() throws Exception {
        createUser();
        long userId = jdbc.queryForObject("SELECT id FROM app_user WHERE username_normalized=?", Long.class, username);
        long ownerRoleId = jdbc.queryForObject("SELECT id FROM role WHERE name='ISP Owner'", Long.class);
        jdbc.update("INSERT INTO user_role (user_id,role_id,assigned_at) VALUES (?,?,?)", userId, ownerRoleId,
                Timestamp.from(Instant.now()));
        String token = auth.login(username, "Safe synthetic pass 29", "role-query-test").token();
        MockHttpServletResponse response = mvc.perform(get("/api/v1/roles")
                        .header("Host", "localhost")
                        .cookie(new jakarta.servlet.http.Cookie("NEXALINK_SESSION", token)))
                .andExpect(status().isOk()).andReturn().getResponse();
        String roleId = UUID.randomUUID().toString();
        response = mvc.perform(get("/api/v1/roles/{id}", roleId)
                        .header("Host", "localhost")
                        .cookie(new jakarta.servlet.http.Cookie("NEXALINK_SESSION", token)))
                .andExpect(status().isNotFound()).andReturn().getResponse();
        assertTrue(response.getContentAsString().contains("RESOURCE_NOT_FOUND"));
        assertTrue(response.getContentAsString().contains("\"status\":404"));
    }

    @Test
    void permissionlessUserGets403() throws Exception {
        createUser();
        String token = auth.login(username, "Safe synthetic pass 29", "role-query-test").token();
        MockHttpServletResponse response = mvc.perform(get("/api/v1/roles")
                        .header("Host", "localhost")
                        .cookie(new jakarta.servlet.http.Cookie("NEXALINK_SESSION", token)))
                .andExpect(status().isForbidden()).andReturn().getResponse();
        assertTrue(response.getContentAsString().contains("FORBIDDEN"));
        mvc.perform(get("/api/v1/permissions").header("Host", "localhost")
                        .cookie(new jakarta.servlet.http.Cookie("NEXALINK_SESSION", token)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/sessions").header("Host", "localhost")
                        .cookie(new jakarta.servlet.http.Cookie("NEXALINK_SESSION", token)))
                .andExpect(status().isForbidden());
    }

    @Test
    void createsRoleAndRejectsDuplicateAndReservedNames() throws Exception {
        Session session = ownerSession();
        String name = "Synthetic " + UUID.randomUUID();
        String body = "{\"name\":\"" + name + "\",\"description\":\"Synthetic role\"}";
        var response = mvc.perform(post("/api/v1/roles").header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String roleId = com.jayway.jsonpath.JsonPath.read(response.getContentAsString(), "$.publicId");
        createdRoleIds.add(roleId);
        assertFalse(roleId.matches("\\d+"));
        mvc.perform(post("/api/v1/roles").header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content(body))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/roles").header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content("{\"name\":\"ISP Owner\"}"))
                .andExpect(status().isConflict());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE entity_type='ROLE' AND entity_id=? AND action='ROLE_CREATED'", Integer.class, roleId));
    }

    @Test
    void updatesRoleOnlyAtCurrentVersionAndBumpsAssignedUsersWithAudit() throws Exception {
        Session session = ownerSession();
        String roleId = createRole(session, "Versioned " + UUID.randomUUID());
        long rolePk = jdbc.queryForObject("SELECT id FROM role WHERE public_id=?", Long.class, roleId);
        long userPk = jdbc.queryForObject("SELECT id FROM app_user WHERE username_normalized=?", Long.class, username);
        jdbc.update("INSERT INTO user_role (user_id,role_id,assigned_at) VALUES (?,?,?)", userPk, rolePk, Timestamp.from(Instant.now()));
        int originalRoleVersion = jdbc.queryForObject("SELECT version FROM role WHERE id=?", Integer.class, rolePk);
        int originalUserVersion = jdbc.queryForObject("SELECT role_version FROM app_user WHERE id=?", Integer.class, userPk);
        String request = "{\"name\":\"Renamed " + UUID.randomUUID() + "\",\"description\":\"changed\",\"active\":true,\"version\":" + originalRoleVersion + "}";
        mvc.perform(put("/api/v1/roles/{id}", roleId).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content(request))
                .andExpect(status().isOk());
        assertEquals(originalRoleVersion + 1, jdbc.queryForObject("SELECT version FROM role WHERE id=?", Integer.class, rolePk));
        assertEquals(originalUserVersion + 1, jdbc.queryForObject("SELECT role_version FROM app_user WHERE id=?", Integer.class, userPk));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE entity_type='ROLE' AND entity_id=? AND action='ROLE_UPDATED'", Integer.class, roleId));
        mvc.perform(put("/api/v1/roles/{id}", roleId).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content(request))
                .andExpect(status().isConflict());
    }

    @Test
    void deletesUnusedCustomRoleAndRejectsSystemOrAssignedRole() throws Exception {
        Session session = ownerSession();
        String unused = createRole(session, "Disposable " + UUID.randomUUID());
        mvc.perform(delete("/api/v1/roles/{id}", unused).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf()))
                .andExpect(status().isNoContent());
        createdRoleIds.remove(unused);
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE entity_type='ROLE' AND entity_id=? AND action='ROLE_DELETED'", Integer.class, unused));

        String ownerId = jdbc.queryForObject("SELECT public_id FROM role WHERE name='ISP Owner'", String.class);
        mvc.perform(delete("/api/v1/roles/{id}", ownerId).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf()))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/v1/roles/{id}", UUID.randomUUID()).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf()))
                .andExpect(status().isNotFound());
        int ownerVersion = jdbc.queryForObject("SELECT version FROM role WHERE public_id=?", Integer.class, ownerId);
        mvc.perform(put("/api/v1/roles/{id}", ownerId).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content("{\"name\":\"Renamed Owner\",\"active\":true,\"version\":" + ownerVersion + "}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/v1/roles/{id}", ownerId).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content("{\"name\":\"ISP Owner\",\"active\":false,\"version\":" + ownerVersion + "}"))
                .andExpect(status().isConflict());

        String assigned = createRole(session, "Assigned " + UUID.randomUUID());
        long rolePk = jdbc.queryForObject("SELECT id FROM role WHERE public_id=?", Long.class, assigned);
        long userPk = jdbc.queryForObject("SELECT id FROM app_user WHERE username_normalized=?", Long.class, username);
        jdbc.update("INSERT INTO user_role (user_id,role_id,assigned_at) VALUES (?,?,?)", userPk, rolePk, Timestamp.from(Instant.now()));
        mvc.perform(delete("/api/v1/roles/{id}", assigned).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf()))
                .andExpect(status().isConflict());
        int assignedVersion = jdbc.queryForObject("SELECT version FROM role WHERE id=?", Integer.class, rolePk);
        mvc.perform(put("/api/v1/roles/{id}", assigned).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content("{\"name\":\"Assigned\",\"active\":false,\"version\":" + assignedVersion + "}"))
                .andExpect(status().isConflict());
    }

    @Test
    void roleWritesRequireRoleManagePermission() throws Exception {
        createUser();
        String token = auth.login(username, "Safe synthetic pass 29", "role-command-test").token();
        String csrf = "synthetic-csrf-token";
        mvc.perform(post("/api/v1/roles").header("Host", "localhost")
                        .cookie(new jakarta.servlet.http.Cookie("NEXALINK_SESSION", token), new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                        .header("X-CSRF-Token", csrf).contentType("application/json")
                        .content("{\"name\":\"No permission\"}"))
                .andExpect(status().isForbidden());
        String ownerId = jdbc.queryForObject("SELECT public_id FROM role WHERE name='ISP Owner'", String.class);
        mvc.perform(put("/api/v1/roles/{id}/permissions", ownerId).header("Host", "localhost")
                        .cookie(new jakarta.servlet.http.Cookie("NEXALINK_SESSION", token), new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                        .header("X-CSRF-Token", csrf).contentType("application/json")
                        .content("{\"version\":0,\"permissions\":[]}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void setsPermissionsWithVersionBumpAuditAndAssignedUserRefresh() throws Exception {
        Session session = ownerSession();
        String roleId = createRole(session, "Permissioned " + UUID.randomUUID());
        long rolePk = jdbc.queryForObject("SELECT id FROM role WHERE public_id=?", Long.class, roleId);
        long userPk = jdbc.queryForObject("SELECT id FROM app_user WHERE username_normalized=?", Long.class, username);
        String assignedUser = "assigned-" + UUID.randomUUID().toString().substring(0, 10);
        extraUsernames.add(assignedUser);
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("INSERT INTO app_user (public_id,username,username_normalized,full_name,password_hash,status,must_change_password,password_changed_at,created_at,updated_at) VALUES (?,?,?,?,?,'ACTIVE',FALSE,?,?,?)",
                UUID.randomUUID().toString(), assignedUser, assignedUser, "Synthetic Assigned", passwords.hash("Safe synthetic pass 29"), now, now, now);
        long assignedPk = jdbc.queryForObject("SELECT id FROM app_user WHERE username_normalized=?", Long.class, assignedUser);
        jdbc.update("INSERT INTO user_role (user_id,role_id,assigned_at) VALUES (?,?,?)", assignedPk, rolePk, now);
        int roleVersion = jdbc.queryForObject("SELECT version FROM role WHERE id=?", Integer.class, rolePk);
        int userVersion = jdbc.queryForObject("SELECT role_version FROM app_user WHERE id=?", Integer.class, assignedPk);
        String body = "{\"version\":" + roleVersion + ",\"permissions\":[{\"permissionCode\":\"customer.view\",\"dataScope\":\"ALL\"}]}";
        mvc.perform(put("/api/v1/roles/{id}/permissions", roleId).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.permissions[0].permissionCode").value("customer.view"));
        assertEquals(roleVersion + 1, jdbc.queryForObject("SELECT version FROM role WHERE id=?", Integer.class, rolePk));
        assertEquals(userVersion + 1, jdbc.queryForObject("SELECT role_version FROM app_user WHERE id=?", Integer.class, assignedPk));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE entity_type='ROLE' AND entity_id=? AND action='ROLE_PERMISSIONS_CHANGED'", Integer.class, roleId));
        mvc.perform(put("/api/v1/roles/{id}/permissions", roleId).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content(body))
                .andExpect(status().isConflict());
        jdbc.update("DELETE FROM user_role WHERE user_id=? AND role_id=?", assignedPk, rolePk);
        jdbc.update("DELETE FROM app_user WHERE id=?", assignedPk);
    }

    @Test
    void permissionCatalogueIsGroupedByAreaAndRequiresRoleManage() throws Exception {
        Session session = ownerSession();
        var response = mvc.perform(get("/api/v1/permissions").header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()))
                .andExpect(status().isOk()).andReturn().getResponse();
        String body = response.getContentAsString();
        List<Map<String, Object>> areas = com.jayway.jsonpath.JsonPath.read(body, "$.areas");
        Map<String, Object> customerArea = areas.stream()
                .filter(area -> "customer".equals(area.get("area"))).findFirst().orElseThrow();
        List<Map<String, Object>> customerPermissions = (List<Map<String, Object>>) customerArea.get("permissions");
        Map<String, Object> customerView = customerPermissions.stream()
                .filter(permission -> "customer.view".equals(permission.get("code"))).findFirst().orElseThrow();
        assertTrue(customerView.containsKey("description"));
    }

    @Test
    void resetToDefaultRestoresSystemRoleMappingsAndBumpsAssignedUsers() throws Exception {
        Session session = ownerSession();
        String roleId = jdbc.queryForObject("SELECT public_id FROM role WHERE name='Manager'", String.class);
        long rolePk = jdbc.queryForObject("SELECT id FROM role WHERE public_id=?", Long.class, roleId);
        extraAuditEntityIds.add(roleId);
        int originalRoleVersion = jdbc.queryForObject("SELECT version FROM role WHERE id=?", Integer.class, rolePk);
        systemRoleSnapshots.put(roleId, snapshotSystemRole(rolePk));
        String targetName = "manager-reset-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        extraUsernames.add(targetName);
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("INSERT INTO app_user (public_id,username,username_normalized,full_name,password_hash,status,must_change_password,password_changed_at,created_at,updated_at) VALUES (?,?,?,?,?,'ACTIVE',FALSE,?,?,?)",
                UUID.randomUUID().toString(), targetName, targetName, "Synthetic Manager User", passwords.hash("Safe synthetic pass 29"), now, now, now);
        long assignedUserId = jdbc.queryForObject("SELECT id FROM app_user WHERE username_normalized=?", Long.class, targetName);
        jdbc.update("INSERT INTO user_role (user_id,role_id,assigned_at) VALUES (?,?,?)", assignedUserId, rolePk, now);
        int userRoleVersion = jdbc.queryForObject("SELECT role_version FROM app_user WHERE id=?", Integer.class, assignedUserId);
        int roleVersion = jdbc.queryForObject("SELECT version FROM role WHERE id=?", Integer.class, rolePk);

        mvc.perform(put("/api/v1/roles/{id}/permissions", roleId).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content("{\"version\":" + roleVersion + ",\"permissions\":[]}"))
                .andExpect(status().isOk());
        assertEquals(userRoleVersion + 1, jdbc.queryForObject("SELECT role_version FROM app_user WHERE id=?", Integer.class, assignedUserId));

        mvc.perform(post("/api/v1/roles/{id}/reset-to-default", roleId).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf()))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.systemRole").value(true));
        List<String> expected = jdbc.query("SELECT p.code,d.data_scope FROM role_permission_default d "
                        + "JOIN permission p ON p.id=d.permission_id WHERE d.role_id=? ORDER BY p.code",
                (rs, row) -> rs.getString(1) + ":" + rs.getString(2), rolePk);
        List<String> actual = jdbc.query("SELECT p.code,rp.data_scope FROM role_permission rp "
                        + "JOIN permission p ON p.id=rp.permission_id WHERE rp.role_id=? ORDER BY p.code",
                (rs, row) -> rs.getString(1) + ":" + rs.getString(2), rolePk);
        assertEquals(expected, actual);
        assertEquals(userRoleVersion + 2, jdbc.queryForObject("SELECT role_version FROM app_user WHERE id=?", Integer.class, assignedUserId));
        assertEquals(roleVersion + 2, jdbc.queryForObject("SELECT version FROM role WHERE id=?", Integer.class, rolePk));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE entity_type='ROLE' AND entity_id=? AND action='ROLE_PERMISSIONS_RESET'", Integer.class, roleId));

        String customRoleId = createRole(session, "No defaults " + UUID.randomUUID());
        mvc.perform(post("/api/v1/roles/{id}/reset-to-default", customRoleId).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf()))
                .andExpect(status().isConflict());
    }

    @Test
    void listsActiveSessionsAndForceEndsOnlyTheSelectedPublicId() throws Exception {
        Session owner = ownerSession();
        String targetName = "session-target-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        extraUsernames.add(targetName);
        Timestamp now = Timestamp.from(Instant.now());
        String targetPublicId = UUID.randomUUID().toString();
        String sessionPublicId = UUID.randomUUID().toString();
        String targetToken = UUID.randomUUID().toString();
        extraAuditEntityIds.add(sessionPublicId);
        jdbc.update("INSERT INTO app_user (public_id,username,username_normalized,full_name,password_hash,status,must_change_password,password_changed_at,created_at,updated_at) VALUES (?,?,?,?,?,'ACTIVE',FALSE,?,?,?)",
                targetPublicId, targetName, targetName, "Synthetic Session Target", passwords.hash("Safe synthetic pass 29"), now, now, now);
        jdbc.update("INSERT INTO user_session (public_id,token_hash,user_id,created_at,last_activity_at,idle_expires_at,absolute_expires_at) VALUES (?,?,?,?,?,?,?)",
                sessionPublicId, tokenHash(targetToken), jdbc.queryForObject("SELECT id FROM app_user WHERE public_id=?", Long.class, targetPublicId),
                now, now, Timestamp.from(now.toInstant().plusSeconds(600)), Timestamp.from(now.toInstant().plusSeconds(43200)));
        assertDoesNotThrow(() -> auth.authenticate(targetToken, false));

        MockHttpServletResponse listResponse = mvc.perform(get("/api/v1/sessions").header("Host", "localhost")
                        .cookie(owner.sessionCookie(), owner.csrfCookie()).param("page", "0").param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.total").value(2))
                .andReturn().getResponse();
        List<Map<String, Object>> matchingSessions = JsonPath.read(listResponse.getContentAsString(),
                "$.items[?(@.publicId == '" + sessionPublicId + "')]");
        assertEquals(1, matchingSessions.size());
        assertEquals(targetPublicId, matchingSessions.getFirst().get("userPublicId"));
        mvc.perform(post("/api/v1/sessions/{id}/end", sessionPublicId).header("Host", "localhost")
                        .cookie(owner.sessionCookie(), owner.csrfCookie()).header("X-CSRF-Token", owner.csrf()))
                .andExpect(status().isNoContent());

        assertEquals("FORCED_END", jdbc.queryForObject("SELECT end_reason FROM user_session WHERE public_id=?", String.class, sessionPublicId));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM login_history WHERE session_id=(SELECT id FROM user_session WHERE public_id=?) AND result='FORCED_END'", Integer.class, sessionPublicId));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE entity_type='USER_SESSION' AND entity_id=? AND action='SESSION_FORCE_END'", Integer.class, sessionPublicId));
        assertThrows(AuthException.class, () -> auth.authenticate(targetToken, false));
        mvc.perform(get("/api/v1/sessions").header("Host", "localhost")
                        .cookie(owner.sessionCookie(), owner.csrfCookie()))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.total").value(1));
        assertDoesNotThrow(() -> auth.authenticate(owner.token(), false));
    }

    @Test
    void cashierPermissionLossIsDeniedOnTheNextRequestWithoutEndingItsSession() throws Exception {
        Session owner = ownerSession();
        AuthService.Profile ownerProfile = auth.authenticate(owner.token(), false);
        String cashierRoleId = jdbc.queryForObject("SELECT public_id FROM role WHERE name='Cashier / Accountant'", String.class);
        long cashierRolePk = jdbc.queryForObject("SELECT id FROM role WHERE public_id=?", Long.class, cashierRoleId);
        extraAuditEntityIds.add(cashierRoleId);
        int originalRoleVersion = jdbc.queryForObject("SELECT version FROM role WHERE id=?", Integer.class, cashierRolePk);
        systemRoleSnapshots.put(cashierRoleId, snapshotSystemRole(cashierRolePk));

        String cashierName = "synthetic-cashier-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        extraUsernames.add(cashierName);
        Timestamp now = Timestamp.from(Instant.now());
        String cashierPublicId = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO app_user (public_id,username,username_normalized,full_name,password_hash,status,must_change_password,password_changed_at,created_at,updated_at) VALUES (?,?,?,?,?,'ACTIVE',FALSE,?,?,?)",
                cashierPublicId, cashierName, cashierName, "Synthetic Cashier", passwords.hash("Safe synthetic pass 29"), now, now, now);
        long cashierUserId = jdbc.queryForObject("SELECT id FROM app_user WHERE public_id=?", Long.class, cashierPublicId);
        jdbc.update("INSERT INTO user_role (user_id,role_id,assigned_at) VALUES (?,?,?)", cashierUserId, cashierRolePk, now);
        String cashierToken = auth.login(cashierName, "Safe synthetic pass 29", "role-version-test").token();
        mvc.perform(get("/api/v1/test/payment-create").header("Host", "localhost")
                        .cookie(new jakarta.servlet.http.Cookie("NEXALINK_SESSION", cashierToken)))
                .andExpect(status().isOk());

        List<RoleAdministrationService.PermissionAssignment> reduced = jdbc.query("SELECT p.code,rp.data_scope FROM role_permission rp "
                        + "JOIN permission p ON p.id=rp.permission_id WHERE rp.role_id=? AND p.code<>'payment.create' ORDER BY p.code",
                (rs, row) -> new RoleAdministrationService.PermissionAssignment(rs.getString(1), rs.getString(2)), cashierRolePk);
        roleAdministration.setPermissions(ownerProfile.id(), ownerProfile, cashierRoleId, reduced, originalRoleVersion);
        assertNull(jdbc.queryForObject("SELECT ended_at FROM user_session WHERE user_id=? AND ended_at IS NULL", Timestamp.class, cashierUserId));
        mvc.perform(get("/api/v1/test/payment-create").header("Host", "localhost")
                        .cookie(new jakarta.servlet.http.Cookie("NEXALINK_SESSION", cashierToken)))
                .andExpect(status().isForbidden());
        roleAdministration.resetToDefault(ownerProfile.id(), ownerProfile, cashierRoleId);
    }

    @Test
    void rejectsMissingDependenciesAndUnknownPermissions() throws Exception {
        Session session = ownerSession();
        String roleId = createRole(session, "Invalid permissions " + UUID.randomUUID());
        mvc.perform(put("/api/v1/roles/{id}/permissions", roleId).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content("{\"version\":0,\"permissions\":[{\"permissionCode\":\"customer.create\",\"dataScope\":\"ALL\"}]}"))
                .andExpect(status().isBadRequest()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.fieldErrors[0].code").value("MISSING_DEPENDENCY"));
        mvc.perform(put("/api/v1/roles/{id}/permissions", roleId).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content("{\"version\":0,\"permissions\":[{\"permissionCode\":\"fake.permission\",\"dataScope\":\"ALL\"}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/roles/{id}/permissions", UUID.randomUUID()).header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content("{\"version\":0,\"permissions\":[]}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsEditingHeldRoleProtectedOwnerPermissionsAndEscalation() throws Exception {
        Session owner = ownerSession();
        String ownRoleId = jdbc.queryForObject("SELECT r.public_id FROM role r JOIN user_role ur ON ur.role_id=r.id JOIN app_user u ON u.id=ur.user_id WHERE u.username_normalized=?", String.class, username);
        mvc.perform(put("/api/v1/roles/{id}/permissions", ownRoleId).header("Host", "localhost")
                        .cookie(owner.sessionCookie(), owner.csrfCookie()).header("X-CSRF-Token", owner.csrf())
                        .contentType("application/json").content("{\"version\":0,\"permissions\":[]}"))
                .andExpect(status().isConflict());

        Session limited = roleManagerSession();
        long ownerRoleId = jdbc.queryForObject("SELECT id FROM role WHERE name='ISP Owner'", Long.class);
        mvc.perform(put("/api/v1/roles/{id}/permissions", jdbc.queryForObject("SELECT public_id FROM role WHERE name='ISP Owner'", String.class)).header("Host", "localhost")
                        .cookie(limited.sessionCookie(), limited.csrfCookie()).header("X-CSRF-Token", limited.csrf())
                        .contentType("application/json").content("{\"version\":" + jdbc.queryForObject("SELECT version FROM role WHERE id=?", Integer.class, ownerRoleId) + ",\"permissions\":[]}"))
                .andExpect(status().isConflict());
        String managerRole = jdbc.queryForObject("SELECT r.public_id FROM role r JOIN user_role ur ON ur.role_id=r.id JOIN app_user u ON u.id=ur.user_id WHERE u.username_normalized=?", String.class, username);
        mvc.perform(put("/api/v1/roles/{id}/permissions", managerRole).header("Host", "localhost")
                        .cookie(limited.sessionCookie(), limited.csrfCookie()).header("X-CSRF-Token", limited.csrf())
                        .contentType("application/json").content("{\"version\":0,\"permissions\":[]}"))
                .andExpect(status().isConflict());
        String target = createRole(limited, "Escalation target " + UUID.randomUUID());
        mvc.perform(put("/api/v1/roles/{id}/permissions", target).header("Host", "localhost")
                        .cookie(limited.sessionCookie(), limited.csrfCookie()).header("X-CSRF-Token", limited.csrf())
                        .contentType("application/json").content("{\"version\":0,\"permissions\":[{\"permissionCode\":\"installation.view\",\"dataScope\":\"ALL\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.fieldErrors[0].code").value("PERMISSION_ESCALATION"));
    }

    @Test
    void everyDeclaredPermissionExistsInPermissionCatalogue() {
        mappings.getHandlerMethods().values().stream()
                .filter(HandlerMethod.class::isInstance)
                .map(HandlerMethod.class::cast)
                .map(method -> method.getMethodAnnotation(com.nexalink.isp.security.RequiresPermission.class))
                .filter(java.util.Objects::nonNull)
                .flatMap(annotation -> java.util.Arrays.stream(annotation.value()))
                .distinct()
                .forEach(code -> assertEquals(1,
                        jdbc.queryForObject("SELECT COUNT(*) FROM permission WHERE code=?", Integer.class, code),
                        "Missing seeded permission " + code));
    }

    @Test
    void publicEndpointAllowlistContainsOnlyLoginCsrfAndPing() {
        Set<String> publicEndpoints = new HashSet<>();
        mappings.getHandlerMethods().forEach((mapping, handler) -> {
            if (!handler.hasMethodAnnotation(com.nexalink.isp.security.PublicEndpoint.class)) return;
            var paths = mapping.getPathPatternsCondition();
            if (paths == null) return;
            paths.getPatterns().forEach(path -> mapping.getMethodsCondition().getMethods().forEach(method ->
                    publicEndpoints.add(method.name() + " " + path.getPatternString())));
        });

        assertEquals(Set.of(
                "POST /api/v1/auth/login",
                "GET /api/v1/auth/csrf",
                "GET /api/v1/system/ping"), publicEndpoints);
    }

    @Test
    void loginSetsStrictHttpOnlySessionCookieOverLoopbackHttp() throws Exception {
        createUser();
        MockHttpServletResponse csrfResponse = mvc.perform(get("/api/v1/auth/csrf")
                        .header("Host", "localhost"))
                .andExpect(status().isOk()).andReturn().getResponse();
        String csrf = com.jayway.jsonpath.JsonPath.read(csrfResponse.getContentAsString(), "$.csrfToken");
        MockHttpServletResponse response = mvc.perform(post("/api/v1/auth/login")
                        .header("Host", "localhost")
                        .cookie(csrfResponse.getCookie("XSRF-TOKEN"))
                        .header("X-CSRF-Token", csrf)
                        .contentType("application/json")
                        .content("{\"username\":\"" + username + "\",\"password\":\"Safe synthetic pass 29\"}"))
                .andExpect(status().isOk()).andReturn().getResponse();

        var cookie = response.getCookie("NEXALINK_SESSION");
        assertNotNull(cookie);
        assertTrue(cookie.isHttpOnly());
        assertFalse(cookie.getSecure());
        assertEquals("/", cookie.getPath());
        assertEquals("Strict", cookie.getAttribute("SameSite"));
        assertEquals(-1, cookie.getMaxAge(), "Session cookie must not set Max-Age");
    }

    @Test
    void userApiCreatesListsUpdatesAndAssignsRolesWithVersionBump(CapturedOutput output) throws Exception {
        Session owner = ownerSession();
        String targetName = "managed" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        extraUsernames.add(targetName);
        var created = mvc.perform(post("/api/v1/users").header("Host", "localhost")
                        .cookie(owner.sessionCookie(), owner.csrfCookie()).header("X-CSRF-Token", owner.csrf())
                        .contentType("application/json").content("{\"username\":\""+targetName+"\",\"fullName\":\"Managed Test User\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String publicId = com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.user.publicId");
        String temporaryPassword = com.jayway.jsonpath.JsonPath.read(created.getContentAsString(), "$.temporaryPassword");
        assertTrue(temporaryPassword.length() >= expectedTemporaryPasswordMinimum());
        assertEquals("no-store", created.getHeader("Cache-Control"));
        String passwordHash = jdbc.queryForObject("SELECT password_hash FROM app_user WHERE public_id=?", String.class, publicId);
        assertTrue(passwords.matches(temporaryPassword, passwordHash));
        assertTrue(jdbc.queryForObject("SELECT must_change_password FROM app_user WHERE public_id=?", Boolean.class, publicId));
        String creationAudit = jdbc.queryForObject("SELECT CONCAT_WS(' ',summary,details) FROM audit_log WHERE entity_type='APP_USER' AND entity_id=? AND action='USER_CREATED'", String.class, publicId);
        assertFalse(creationAudit.contains(temporaryPassword));
        assertFalse(output.getAll().contains(temporaryPassword));

        mvc.perform(get("/api/v1/users").header("Host", "localhost")
                        .cookie(owner.sessionCookie(), owner.csrfCookie()).param("q",targetName).param("status","ACTIVE"))
                .andExpect(status().isOk()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.total").value(1))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.items[0].publicId").value(publicId));

        mvc.perform(put("/api/v1/users/{id}",publicId).header("Host", "localhost")
                        .cookie(owner.sessionCookie(), owner.csrfCookie()).header("X-CSRF-Token", owner.csrf())
                        .contentType("application/json").content("{\"username\":\""+targetName+"\",\"fullName\":\"Updated User\",\"version\":0}"))
                .andExpect(status().isOk()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.version").value(1));
        mvc.perform(put("/api/v1/users/{id}",publicId).header("Host", "localhost")
                        .cookie(owner.sessionCookie(), owner.csrfCookie()).header("X-CSRF-Token", owner.csrf())
                        .contentType("application/json").content("{\"username\":\""+targetName+"\",\"fullName\":\"Stale Update\",\"version\":0}"))
                .andExpect(status().isConflict());

        String roleId=jdbc.queryForObject("SELECT public_id FROM role WHERE name='Manager'",String.class);
        mvc.perform(put("/api/v1/users/{id}/roles",publicId).header("Host", "localhost")
                        .cookie(owner.sessionCookie(), owner.csrfCookie()).header("X-CSRF-Token", owner.csrf())
                        .contentType("application/json").content("{\"roleIds\":[\""+roleId+"\"]}"))
                .andExpect(status().isOk()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.roles[0].publicId").value(roleId));
        assertEquals(2,jdbc.queryForObject("SELECT role_version FROM app_user WHERE public_id=?",Integer.class,publicId));
    }

    @Test
    void userActivationAndDeactivationAreAuditedAndChangeStatus() throws Exception {
        Session owner=ownerSession();
        String targetName="toggle"+UUID.randomUUID().toString().replace("-", "").substring(0,8);
        extraUsernames.add(targetName);
        var created=mvc.perform(post("/api/v1/users").header("Host","localhost")
                        .cookie(owner.sessionCookie(),owner.csrfCookie()).header("X-CSRF-Token",owner.csrf())
                        .contentType("application/json").content("{\"username\":\""+targetName+"\",\"fullName\":\"Toggle User\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String publicId=com.jayway.jsonpath.JsonPath.read(created.getContentAsString(),"$.user.publicId");
        mvc.perform(post("/api/v1/users/{id}/deactivate",publicId).header("Host","localhost")
                        .cookie(owner.sessionCookie(),owner.csrfCookie()).header("X-CSRF-Token",owner.csrf()))
                .andExpect(status().isOk()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.status").value("INACTIVE"));
        mvc.perform(post("/api/v1/users/{id}/activate",publicId).header("Host","localhost")
                        .cookie(owner.sessionCookie(),owner.csrfCookie()).header("X-CSRF-Token",owner.csrf()))
                .andExpect(status().isOk()).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void ownerCanUnlockAndResetPasswordAndBothClearLockoutState(CapturedOutput output) throws Exception {
        Session owner=ownerSession();
        int activeOwners=jdbc.queryForObject("SELECT COUNT(DISTINCT u.id) FROM app_user u JOIN user_role ur ON ur.user_id=u.id JOIN role r ON r.id=ur.role_id WHERE u.status='ACTIVE' AND r.name='ISP Owner'",Integer.class);
        if (activeOwners==1) {
            mvc.perform(post("/api/v1/users/{id}/deactivate",jdbc.queryForObject("SELECT public_id FROM app_user WHERE username_normalized=?",String.class,username))
                            .header("Host","localhost").cookie(owner.sessionCookie(),owner.csrfCookie()).header("X-CSRF-Token",owner.csrf()))
                    .andExpect(status().isBadRequest())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.fieldErrors[0].code").value("LAST_OWNER_PROTECTED"));
        }
        String targetName="reset"+UUID.randomUUID().toString().replace("-", "").substring(0,8);
        extraUsernames.add(targetName);
        var created=mvc.perform(post("/api/v1/users").header("Host","localhost")
                        .cookie(owner.sessionCookie(),owner.csrfCookie()).header("X-CSRF-Token",owner.csrf())
                        .contentType("application/json").content("{\"username\":\""+targetName+"\",\"fullName\":\"Reset User\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String publicId=com.jayway.jsonpath.JsonPath.read(created.getContentAsString(),"$.user.publicId");
        long userId=jdbc.queryForObject("SELECT id FROM app_user WHERE public_id=?",Long.class,publicId);
        jdbc.update("UPDATE app_user SET failed_attempts=5,locked_until=?,consecutive_lockouts=3 WHERE id=?",
                Timestamp.from(Instant.now().plusSeconds(600)),userId);
        mvc.perform(post("/api/v1/users/{id}/unlock",publicId).header("Host","localhost")
                        .cookie(owner.sessionCookie(),owner.csrfCookie()).header("X-CSRF-Token",owner.csrf()))
                .andExpect(status().isOk());
        assertLockoutCleared(userId);
        jdbc.update("UPDATE app_user SET failed_attempts=4,locked_until=?,consecutive_lockouts=2 WHERE id=?",
                Timestamp.from(Instant.now().plusSeconds(600)),userId);
        var reset=mvc.perform(post("/api/v1/users/{id}/reset-password",publicId).header("Host","localhost")
                        .cookie(owner.sessionCookie(),owner.csrfCookie()).header("X-CSRF-Token",owner.csrf()))
                .andExpect(status().isOk()).andReturn().getResponse();
        String temporaryPassword=com.jayway.jsonpath.JsonPath.read(reset.getContentAsString(),"$.temporaryPassword");
        assertTrue(temporaryPassword.length()>=expectedTemporaryPasswordMinimum());
        assertEquals("no-store",reset.getHeader("Cache-Control"));
        assertTrue(passwords.matches(temporaryPassword,jdbc.queryForObject("SELECT password_hash FROM app_user WHERE id=?",String.class,userId)));
        assertTrue(jdbc.queryForObject("SELECT must_change_password FROM app_user WHERE id=?",Boolean.class,userId));
        String resetAudit=jdbc.queryForObject("SELECT CONCAT_WS(' ',summary,details) FROM audit_log WHERE entity_type='APP_USER' AND entity_id=? AND action='USER_PASSWORD_RESET'",String.class,publicId);
        assertFalse(resetAudit.contains(temporaryPassword));
        assertFalse(output.getAll().contains(temporaryPassword));
        assertLockoutCleared(userId);
    }

    @Test
    void concurrentDeactivationCannotRemoveEveryActiveOwner() throws Exception {
        ownerSession();
        String secondName="owner"+UUID.randomUUID().toString().replace("-", "").substring(0,8);
        extraUsernames.add(secondName);
        Timestamp now=Timestamp.from(Instant.now());
        String secondPublicId=UUID.randomUUID().toString();
        jdbc.update("INSERT INTO app_user (public_id,username,username_normalized,full_name,password_hash,status,must_change_password,password_changed_at,created_at,updated_at) VALUES (?,?,?,?,?,'ACTIVE',FALSE,?,?,?)",
                secondPublicId,secondName,secondName,"Synthetic second owner",passwords.hash("Safe synthetic pass 29"),now,now,now);
        long secondId=jdbc.queryForObject("SELECT id FROM app_user WHERE public_id=?",Long.class,secondPublicId);
        long ownerRole=jdbc.queryForObject("SELECT id FROM role WHERE name='ISP Owner'",Long.class);
        jdbc.update("INSERT INTO user_role (user_id,role_id,assigned_at) VALUES (?,?,?)",secondId,ownerRole,now);
        String firstPublicId=jdbc.queryForObject("SELECT public_id FROM app_user WHERE username_normalized=?",String.class,username);
        int before=jdbc.queryForObject("SELECT COUNT(DISTINCT u.id) FROM app_user u JOIN user_role ur ON ur.user_id=u.id JOIN role r ON r.id=ur.role_id WHERE u.status='ACTIVE' AND r.name='ISP Owner'",Integer.class);
        CountDownLatch start=new CountDownLatch(1);
        try (ExecutorService pool=Executors.newFixedThreadPool(2)) {
            Future<?> first=pool.submit(()->{ await(start); userAdministration.setActive(firstPublicId,firstPublicId,false); });
            Future<?> second=pool.submit(()->{ await(start); userAdministration.setActive(firstPublicId,secondPublicId,false); });
            start.countDown();
            try { first.get(); } catch (java.util.concurrent.ExecutionException ignored) { }
            try { second.get(); } catch (java.util.concurrent.ExecutionException ignored) { }
        }
        int after=jdbc.queryForObject("SELECT COUNT(DISTINCT u.id) FROM app_user u JOIN user_role ur ON ur.user_id=u.id JOIN role r ON r.id=ur.role_id WHERE u.status='ACTIVE' AND r.name='ISP Owner'",Integer.class);
        assertTrue(after>=1);
        if (before==2) assertEquals(1,after,"exactly one concurrent deactivation must be rejected");
    }

    private void assertLockoutCleared(long userId) {
        assertEquals(0,jdbc.queryForObject("SELECT failed_attempts FROM app_user WHERE id=?",Integer.class,userId));
        assertNull(jdbc.queryForObject("SELECT locked_until FROM app_user WHERE id=?",Timestamp.class,userId));
        assertEquals(0,jdbc.queryForObject("SELECT consecutive_lockouts FROM app_user WHERE id=?",Integer.class,userId));
    }
    private int expectedTemporaryPasswordMinimum() {
        var configured = jdbc.query("SELECT setting_value FROM system_setting WHERE setting_key=?",
                (rs, row) -> Integer.parseInt(rs.getString(1)), "security.password_min_length");
        return Math.max(16, configured.isEmpty() ? 16 : configured.getFirst());
    }
    private static String tokenHash(String token) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
    private static void await(CountDownLatch latch) {
        try { latch.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
    }

    private void createUser() {
        username = "role-test-" + UUID.randomUUID().toString().substring(0, 12);
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("""
                INSERT INTO app_user (public_id,username,username_normalized,full_name,password_hash,status,
                    must_change_password,password_changed_at,created_at,updated_at)
                VALUES (?,?,?,?,?,'ACTIVE',FALSE,?,?,?)
                """, UUID.randomUUID().toString(), username, username, "Synthetic Role Test",
                passwords.hash("Safe synthetic pass 29"), now, now, now);
    }

    private Session ownerSession() {
        createUser();
        long userId = jdbc.queryForObject("SELECT id FROM app_user WHERE username_normalized=?", Long.class, username);
        long ownerRoleId = jdbc.queryForObject("SELECT id FROM role WHERE name='ISP Owner'", Long.class);
        jdbc.update("INSERT INTO user_role (user_id,role_id,assigned_at) VALUES (?,?,?)", userId, ownerRoleId, Timestamp.from(Instant.now()));
        String token = auth.login(username, "Safe synthetic pass 29", "role-command-test").token();
        auth.reauthenticate(token, "Safe synthetic pass 29");
        String csrf = "synthetic-csrf-token";
        return new Session(token, csrf, new jakarta.servlet.http.Cookie("NEXALINK_SESSION", token),
                new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf));
    }

    private Session roleManagerSession() {
        String actorName = "permission-manager-" + UUID.randomUUID().toString().substring(0, 8);
        extraUsernames.add(actorName);
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("INSERT INTO app_user (public_id,username,username_normalized,full_name,password_hash,status,must_change_password,password_changed_at,created_at,updated_at) VALUES (?,?,?,?,?,'ACTIVE',FALSE,?,?,?)",
                UUID.randomUUID().toString(), actorName, actorName, "Synthetic Permission Manager", passwords.hash("Safe synthetic pass 29"), now, now, now);
        long actorId = jdbc.queryForObject("SELECT id FROM app_user WHERE username_normalized=?", Long.class, actorName);
        String rolePublicId = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO role (public_id,name,description,is_system,is_protected,active,created_at,updated_at) VALUES (?,?,NULL,FALSE,FALSE,TRUE,?,?)",
                rolePublicId, "Synthetic permission manager " + actorName, now, now);
        createdRoleIds.add(rolePublicId);
        long roleId = jdbc.queryForObject("SELECT id FROM role WHERE public_id=?", Long.class, rolePublicId);
        jdbc.update("INSERT INTO role_permission (role_id,permission_id,data_scope) SELECT ?,id,'ALL' FROM permission WHERE code='role.manage'", roleId);
        jdbc.update("INSERT INTO role_permission (role_id,permission_id,data_scope) SELECT ?,id,'ASSIGNED' FROM permission WHERE code='installation.view'", roleId);
        jdbc.update("INSERT INTO user_role (user_id,role_id,assigned_at) VALUES (?,?,?)", actorId, roleId, now);
        String token = auth.login(actorName, "Safe synthetic pass 29", "role-permission-test").token();
        auth.reauthenticate(token, "Safe synthetic pass 29");
        String csrf = "synthetic-csrf-token";
        return new Session(token, csrf, new jakarta.servlet.http.Cookie("NEXALINK_SESSION", token),
                new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf));
    }

    private String createRole(Session session, String name) throws Exception {
        var response = mvc.perform(post("/api/v1/roles").header("Host", "localhost")
                        .cookie(session.sessionCookie(), session.csrfCookie()).header("X-CSRF-Token", session.csrf())
                        .contentType("application/json").content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String publicId = com.jayway.jsonpath.JsonPath.read(response.getContentAsString(), "$.publicId");
        createdRoleIds.add(publicId);
        return publicId;
    }

    private record Session(String token, String csrf, jakarta.servlet.http.Cookie sessionCookie,
                           jakarta.servlet.http.Cookie csrfCookie) {}
}
