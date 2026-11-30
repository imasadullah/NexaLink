package com.nexalink.isp.security;

import com.nexalink.isp.identity.api.SessionAuthenticationFilter;
import com.nexalink.isp.identity.application.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;


@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class AuthorizationConfiguration implements WebMvcConfigurer {
    @Override public void addInterceptors(InterceptorRegistry registry) { registry.addInterceptor(new AuthorizationInterceptor()); }

    static final class AuthorizationInterceptor implements HandlerInterceptor {
        @Override public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
            if (!(handler instanceof HandlerMethod method)) return true;
            if (method.hasMethodAnnotation(PublicEndpoint.class)) return true;
            AuthService.Profile profile = (AuthService.Profile) request.getAttribute(SessionAuthenticationFilter.CURRENT_PROFILE);
            if (profile == null) return deny(response, HttpServletResponse.SC_UNAUTHORIZED, "AUTHENTICATION_REQUIRED");
            if (method.hasMethodAnnotation(AuthenticatedOnly.class)) return true;
            RequiresPermission requirement = method.getMethodAnnotation(RequiresPermission.class);
            if (requirement == null) return deny(response, HttpServletResponse.SC_FORBIDDEN, "FORBIDDEN");
            CurrentUser user = new CurrentUser(profile);
            String[] codes = requirement.value();
            boolean allowed = requirement.allOf()
                    ? java.util.Arrays.stream(codes).allMatch(user::has)
                    : java.util.Arrays.stream(codes).anyMatch(user::has);
            if (!allowed) return deny(response, HttpServletResponse.SC_FORBIDDEN, "FORBIDDEN");
            if (method.hasMethodAnnotation(RequiresRecentAuth.class) && !profile.recentlyAuthenticated()) {
                return deny(response, HttpServletResponse.SC_FORBIDDEN, "AUTH_REAUTH_REQUIRED");
            }
            return true;
        }

        private boolean deny(HttpServletResponse response, int status, String code) throws Exception {
            response.setStatus(status);
            response.setContentType("application/json");
            response.getWriter().write("{\"errorCode\":\"" + code + "\"}");
            return false;
        }
    }
}
