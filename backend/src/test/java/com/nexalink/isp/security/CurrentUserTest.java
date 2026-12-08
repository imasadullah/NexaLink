package com.nexalink.isp.security;

import com.nexalink.isp.identity.application.AuthService;
import com.nexalink.isp.identity.application.Permission;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CurrentUserTest {
    @Test void permissionScopesUseBroadestGrant() {
        CurrentUser user = new CurrentUser(profile(List.of(
                new Permission("customer.view", "OWN_CREATED"),
                new Permission("customer.view", "ALL"),
                new Permission("connection.view", "ASSIGNED"))));
        assertTrue(user.has("customer.view"));
        assertEquals("ALL", user.scopeOf("customer.view"));
        assertEquals("ASSIGNED", user.scopeOf("connection.view"));
        assertNull(user.scopeOf("missing.view"));
        assertEquals("employee-public-id", user.employeeId());
    }

    @Test void undeclaredEndpointsFailValidation() throws Exception {
        org.springframework.web.method.HandlerMethod method = new org.springframework.web.method.HandlerMethod(
                new UndeclaredController(), UndeclaredController.class.getMethod("route"));
        assertThrows(IllegalStateException.class, () -> EndpointDeclarationValidator.validateDeclaration(method, java.util.Set.of("/test")));
    }

    @Test void emptyPermissionDeclarationsAreRejected() throws Exception {
        org.springframework.web.method.HandlerMethod method = new org.springframework.web.method.HandlerMethod(
                new EmptyPermissionController(), EmptyPermissionController.class.getMethod("route"));
        assertThrows(IllegalStateException.class, () -> EndpointDeclarationValidator.validateDeclaration(method, java.util.Set.of("/test")));
    }

    static class UndeclaredController { public void route() {} }
    static class EmptyPermissionController { @RequiresPermission public void route() {} }

    @Test void declaredPublicEndpointPassesValidation() throws Exception {
        org.springframework.web.method.HandlerMethod method = new org.springframework.web.method.HandlerMethod(
                new DeclaredController(), DeclaredController.class.getMethod("route"));
        assertDoesNotThrow(() -> EndpointDeclarationValidator.validateDeclaration(method, java.util.Set.of("/test")));
    }

    static class DeclaredController { @PublicEndpoint public void route() {} }

    @Test void authenticatedOnlyIsLimitedToAuthControllerLifecycleRoutes() throws Exception {
        org.springframework.web.method.HandlerMethod method = new org.springframework.web.method.HandlerMethod(
                new AuthenticatedController(), AuthenticatedController.class.getMethod("route"));
        assertThrows(IllegalStateException.class,
                () -> EndpointDeclarationValidator.validateDeclaration(method, java.util.Set.of("/api/v1/auth/logout")));
    }
    static class AuthenticatedController { @AuthenticatedOnly public void route() {} }

    @Test void auditQueryEndpointsRequireAuditViewPermission() throws Exception {
        var controller = new com.nexalink.isp.audit.AuditQueryController(null);
        var auditMethod = java.util.Arrays.stream(controller.getClass().getDeclaredMethods())
                .filter(method -> method.getName().equals("audit"))
                .findFirst().orElseThrow();
        var loginHistoryMethod = java.util.Arrays.stream(controller.getClass().getDeclaredMethods())
                .filter(method -> method.getName().equals("loginHistory"))
                .findFirst().orElseThrow();
        var audit = new org.springframework.web.method.HandlerMethod(controller,
                auditMethod);
        var login = new org.springframework.web.method.HandlerMethod(controller,
                loginHistoryMethod);
        assertArrayEquals(new String[]{"audit.view"}, audit.getMethodAnnotation(RequiresPermission.class).value());
        assertArrayEquals(new String[]{"audit.view"}, login.getMethodAnnotation(RequiresPermission.class).value());
        var request = new org.springframework.mock.web.MockHttpServletRequest();
        request.setAttribute(com.nexalink.isp.identity.api.SessionAuthenticationFilter.CURRENT_PROFILE,
                profile(List.of(new Permission("audit.view", "ALL"))));
        assertTrue(new AuthorizationConfiguration.AuthorizationInterceptor().preHandle(request,
                new org.springframework.mock.web.MockHttpServletResponse(), audit));
    }

    @Test void recentAuthAnnotationDeniesStaleSession() throws Exception {
        org.springframework.web.method.HandlerMethod method = new org.springframework.web.method.HandlerMethod(
                new SensitiveController(), SensitiveController.class.getMethod("route"));
        org.springframework.mock.web.MockHttpServletRequest request = new org.springframework.mock.web.MockHttpServletRequest();
        request.setAttribute(com.nexalink.isp.identity.api.SessionAuthenticationFilter.CURRENT_PROFILE, profile(List.of(
                new Permission("payment.reverse", "ALL"))));
        org.springframework.mock.web.MockHttpServletResponse response = new org.springframework.mock.web.MockHttpServletResponse();
        boolean allowed = new AuthorizationConfiguration.AuthorizationInterceptor().preHandle(request, response, method);
        assertFalse(allowed);
        assertEquals(403, response.getStatus());
        assertTrue(response.getContentAsString().contains("AUTH_REAUTH_REQUIRED"));
    }

    static class SensitiveController {
        @RequiresPermission("payment.reverse") @RequiresRecentAuth public void route() {}
    }

    @Test void roleRulesPreventEscalationSelfEditAndMissingDependencies() {
        assertFalse(AuthorizationRules.mayGrant(java.util.Set.of("customer.view"),
                java.util.Set.of("payment.reverse"), false));
        assertTrue(AuthorizationRules.mayGrant(java.util.Set.of(), java.util.Set.of("payment.reverse"), true));
        assertFalse(AuthorizationRules.mayEditRoles("same-user", "same-user"));
        assertFalse(AuthorizationRules.mayModifyRole(true));
        assertEquals(List.of("payment.view", "receipt.print"), AuthorizationRules.missingDependencies(
                java.util.Set.of("payment.proof.upload", "receipt.reprint"),
                java.util.Set.of("payment.view", "receipt.print")));
        assertTrue(AuthorizationRules.missingDependencies(java.util.Set.of("customer.create", "customer.view"),
                java.util.Set.of("customer.view")).isEmpty());
    }

    private AuthService.Profile profile(List<Permission> permissions) {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        return new AuthService.Profile("public-user-id", "tester", "Test User", "employee-public-id",
                List.of(), permissions, false, 1, false, now, now, now.plusSeconds(60), now.plusSeconds(600));
    }
}
