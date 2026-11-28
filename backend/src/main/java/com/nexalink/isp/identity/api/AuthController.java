package com.nexalink.isp.identity.api;

import com.nexalink.isp.identity.application.AuthException;
import com.nexalink.isp.identity.application.AuthService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.Duration;

@RestController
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
    public AuthService.Profile login(@RequestBody LoginRequest body, HttpServletRequest request,
                                     HttpServletResponse response) {
        if (body == null || body.username() == null || body.password() == null) throw new IllegalArgumentException("username and password are required");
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
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        auth.logout(cookie(request));
        expireCookie(request, response);
    }

    @GetMapping("/me")
    public AuthService.Profile me(HttpServletRequest request) {
        return auth.authenticate(cookie(request), true);
    }

    @GetMapping("/session")
    public SessionResponse session(HttpServletRequest request) {
        AuthService.Profile profile = auth.authenticate(cookie(request), false);
        return new SessionResponse(Math.max(0, Duration.between(clock.instant(), profile.idleExpiresAt()).toSeconds()),
                profile.idleExpiresAt(), profile.absoluteExpiresAt());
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

    public record LoginRequest(String username, String password) {}
    public record SessionResponse(long idleSecondsRemaining, java.time.Instant idleExpiresAt,
                                  java.time.Instant absoluteExpiresAt) {}
}
