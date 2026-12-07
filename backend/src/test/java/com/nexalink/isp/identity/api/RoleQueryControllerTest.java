package com.nexalink.isp.identity.api;

import com.nexalink.isp.identity.PasswordHasher;
import com.nexalink.isp.identity.application.AuthService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RoleQueryControllerTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired RoleQueryController roles;
    @Autowired AuthService auth;
    @Autowired PasswordHasher passwords;
    @Autowired MockMvc mvc;
    @Autowired RequestMappingHandlerMapping mappings;
    private String username;
    private final java.util.List<String> createdRoleIds = new java.util.ArrayList<>();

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
            jdbc.update("DELETE ur FROM user_role ur JOIN app_user u ON u.id=ur.user_id WHERE u.username_normalized=?", username);
            jdbc.update("DELETE FROM app_user WHERE username_normalized=?", username);
        }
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
