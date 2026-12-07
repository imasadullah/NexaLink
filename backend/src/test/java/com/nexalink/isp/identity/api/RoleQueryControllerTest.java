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

    @AfterEach
    void cleanup() {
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
}
