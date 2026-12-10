package com.nexalink.isp.identity.api;

import com.nexalink.isp.identity.application.AuthException;
import com.nexalink.isp.identity.application.AuthService;
import com.nexalink.isp.common.api.ApiErrorResponse;
import com.nexalink.isp.common.api.ApiValidationException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import com.nexalink.isp.security.PublicEndpoint;
import com.nexalink.isp.security.AuthenticatedOnly;

@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequestMapping("/api/v1/auth")
public class AuthController {
    static final String SESSION_COOKIE = "NEXALINK_SESSION";
    private final AuthService auth;
    private final Clock clock;

    public AuthController(AuthService auth, Clock clock) {
        this.auth = auth;
        this.clock = clock;
    }

    @PostMapping("/login")
    @PublicEndpoint
    public AuthService.Profile login(@RequestBody LoginRequest body, HttpServletRequest request,
                                     HttpServletResponse response) {
        if (body == null) throw required("username and password are required");
        if (body.username() == null || body.username().isBlank()) throw required("username is required");
        if (body.password() == null || body.password().isEmpty()) throw required("password is required");
        AuthService.LoginResult result = auth.login(body.username(), body.password(), request.getHeader("User-Agent"));
        Cookie cookie = new Cookie(SESSION_COOKIE, result.token());
        cookie.setPath("/");
        cookie.setHttpOnly(true);
        cookie.setSecure(request.isSecure());
        cookie.setAttribute("SameSite", "Strict");
        cookie.setMaxAge((int) Duration.between(clock.instant(), result.profile().absoluteExpiresAt()).toSeconds());
        response.addCookie(cookie);
        return result.profile();
    }

    @PostMapping("/logout")
    @AuthenticatedOnly
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        auth.logout(cookie(request));
        expireCookie(request, response);
    }

    @GetMapping("/me")
    @AuthenticatedOnly
    public AuthService.Profile me(HttpServletRequest request) {
        return auth.authenticate(cookie(request), true);
    }

    @GetMapping("/session")
    @AuthenticatedOnly
    public SessionResponse session(HttpServletRequest request) {
        AuthService.Profile profile = auth.authenticate(cookie(request), false);
        return new SessionResponse(Math.max(0, Duration.between(clock.instant(), profile.idleExpiresAt()).toSeconds()),
                Math.max(0, Duration.between(clock.instant(), profile.absoluteExpiresAt()).toSeconds()),
                profile.idleExpiresAt(), profile.absoluteExpiresAt());
    }

    @PostMapping("/change-password")
    @AuthenticatedOnly
    public void changePassword(@RequestBody ChangePasswordRequest body, HttpServletRequest request) {
        if (body == null || body.currentPassword() == null || body.newPassword() == null) {
            throw required("currentPassword and newPassword are required");
        }
        auth.changePassword(cookie(request), body.currentPassword(), body.newPassword());
    }

    @PostMapping("/reauthenticate")
    @AuthenticatedOnly
    public ReauthenticationResponse reauthenticate(@RequestBody ReauthenticationRequest body,
                                                   HttpServletRequest request) {
        if (body == null || body.password() == null) throw required("password is required");
        return new ReauthenticationResponse(auth.reauthenticate(cookie(request), body.password()));
    }

    private void expireCookie(HttpServletRequest request, HttpServletResponse response) {
        Cookie cookie = new Cookie(SESSION_COOKIE, "");
        cookie.setPath("/");
        cookie.setHttpOnly(true);
        cookie.setSecure(request.isSecure());
        cookie.setAttribute("SameSite", "Strict");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
    }

    static String cookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) for (Cookie cookie : cookies) if (SESSION_COOKIE.equals(cookie.getName())) return cookie.getValue();
        return null;
    }

    private static ApiValidationException required(String message) {
        return new ApiValidationException(List.of(new ApiErrorResponse.FieldError("body", "REQUIRED", message)));
    }

    public record LoginRequest(String username, String password) {}
    public record ChangePasswordRequest(String currentPassword, String newPassword) {}
    public record ReauthenticationRequest(String password) {}
    public record ReauthenticationResponse(java.time.Instant validUntil) {}
    public record SessionResponse(long idleSecondsRemaining, long absoluteSecondsRemaining,
                                  java.time.Instant idleExpiresAt,
                                  java.time.Instant absoluteExpiresAt) {}
}
