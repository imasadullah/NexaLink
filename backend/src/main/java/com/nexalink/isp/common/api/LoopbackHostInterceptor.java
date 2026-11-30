package com.nexalink.isp.common.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Rejects non-loopback Host authorities before dispatching application endpoints. */
@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public final class LoopbackHostInterceptor implements HandlerInterceptor, WebMvcConfigurer {
    private static final Pattern AUTHORITY = Pattern.compile("^(localhost|127\\.0\\.0\\.1|\\[::1\\])(?::([0-9]{1,5}))?$", Pattern.CASE_INSENSITIVE);

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String host = request.getHeader("Host");
        if (!isLoopbackAuthority(host)) {
            throw new ApiValidationException(List.of(new ApiErrorResponse.FieldError(
                    "Host", "LOOPBACK_REQUIRED", "Requests must use a loopback host.")));
        }
        return true;
    }

    static boolean isLoopbackAuthority(String authority) {
        if (authority == null) return false;
        Matcher matcher = AUTHORITY.matcher(authority.trim().toLowerCase(Locale.ROOT));
        if (!matcher.matches()) return false;
        String port = matcher.group(2);
        return port == null || (Integer.parseInt(port) >= 1 && Integer.parseInt(port) <= 65535);
    }
}
