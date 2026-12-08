package com.nexalink.isp.identity.api;

import com.nexalink.isp.common.api.RequestSecurityFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Order(Ordered.LOWEST_PRECEDENCE - 10)
public class CsrfFilter extends OncePerRequestFilter {
    private static final String TOKEN_HEADER = "X-CSRF-Token";
    private static final String[] SAFE_METHODS = {"GET", "HEAD", "OPTIONS"};

    private final Clock clock;

    public CsrfFilter(Clock clock) {
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = IdentityRequestPath.from(request);
        if (!path.startsWith("/api/v1/")) {
            return true;
        }
        for (String method : SAFE_METHODS) {
            if (method.equals(request.getMethod())) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String cookieToken = null;
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (CsrfController.COOKIE_NAME.equals(cookie.getName())) {
                    cookieToken = cookie.getValue();
                    break;
                }
            }
        }
        String headerToken = request.getHeader(TOKEN_HEADER);
        if (cookieToken == null || headerToken == null || !constantTimeEquals(cookieToken, headerToken)) {
            String correlationId = (String) request.getAttribute(RequestSecurityFilter.CORRELATION_ID_ATTRIBUTE);
            if (correlationId == null) {
                correlationId = UUID.randomUUID().toString();
            }
            response.setHeader(RequestSecurityFilter.CORRELATION_ID_HEADER, correlationId);
            response.setHeader("Cache-Control", "no-store");
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"type\":\"https://isp.local/errors/CSRF_INVALID\","
                    + "\"title\":\"CSRF validation failed\",\"status\":403,"
                    + "\"errorCode\":\"CSRF_INVALID\","
                    + "\"detail\":\"The request could not be verified.\","
                    + "\"fieldErrors\":[],\"correlationId\":\"" + correlationId + "\","
                    + "\"timestamp\":\"" + Instant.now(clock) + "\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean constantTimeEquals(String left, String right) {
        return java.security.MessageDigest.isEqual(left.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                right.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
