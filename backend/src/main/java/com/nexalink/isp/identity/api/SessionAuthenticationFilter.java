package com.nexalink.isp.identity.api;

import com.nexalink.isp.common.api.ApiErrorWriter;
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
    private final ApiErrorWriter errorWriter;

    public SessionAuthenticationFilter(AuthService auth, ApiErrorWriter errorWriter) {
        this.auth = auth;
        this.errorWriter = errorWriter;
    }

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
                errorWriter.write(request, response, HttpServletResponse.SC_FORBIDDEN,
                        "AUTH_PASSWORD_CHANGE_REQUIRED", "Password change required",
                        "Change your password to continue.");
                return;
            }
            chain.doFilter(request, response);
        } catch (AuthException exception) {
            errorWriter.write(request, response, HttpServletResponse.SC_UNAUTHORIZED,
                    exception.code(), "Authentication failed", "The session is invalid or has expired.");
        }
    }

    private boolean allowedDuringForcedChange(String path) {
        return path.equals("/api/v1/auth/change-password") || path.equals("/api/v1/auth/logout")
                || path.equals("/api/v1/auth/me") || path.equals("/api/v1/auth/session");
    }
}
