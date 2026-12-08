package com.nexalink.isp.identity.api;

import com.nexalink.isp.identity.application.AuthException;
import com.nexalink.isp.identity.application.AuthService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Order(Ordered.LOWEST_PRECEDENCE - 5)
public class SessionAuthenticationFilter extends OncePerRequestFilter {
    public static final String CURRENT_PROFILE = SessionAuthenticationFilter.class.getName() + ".profile";
    private final AuthService auth;

    public SessionAuthenticationFilter(AuthService auth) { this.auth = auth; }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = IdentityRequestPath.from(request);
        return !path.startsWith("/api/v1/") || path.equals("/api/v1/auth/login")
                || path.equals("/api/v1/auth/csrf") || path.equals("/api/v1/system/ping");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            String path = IdentityRequestPath.from(request);
            boolean touch = !"/api/v1/auth/session".equals(path);
            AuthService.Profile profile = auth.authenticate(AuthController.cookie(request), touch);
            request.setAttribute(CURRENT_PROFILE, profile);
            if (profile.mustChangePassword() && !allowedDuringForcedChange(path)) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json");
                response.getWriter().write("{\"errorCode\":\"AUTH_PASSWORD_CHANGE_REQUIRED\"}");
                return;
            }
            chain.doFilter(request, response);
        } catch (AuthException exception) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"errorCode\":\"" + exception.code() + "\"}");
        }
    }

    private boolean allowedDuringForcedChange(String path) {
        return path.equals("/api/v1/auth/change-password") || path.equals("/api/v1/auth/logout")
                || path.equals("/api/v1/auth/me") || path.equals("/api/v1/auth/session");
    }
}
