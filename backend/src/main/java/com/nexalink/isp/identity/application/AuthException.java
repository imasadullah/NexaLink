package com.nexalink.isp.identity.application;

import java.time.Instant;

public final class AuthException extends RuntimeException {
    private final String code;
    private final Instant lockedUntil;

    private AuthException(String code, Instant lockedUntil) {
        super(code);
        this.code = code;
        this.lockedUntil = lockedUntil;
    }

    public String code() { return code; }
    public Instant lockedUntil() { return lockedUntil; }

    public static AuthException invalidCredentials() { return new AuthException("AUTH_INVALID_CREDENTIALS", null); }
    public static AuthException inactive() { return new AuthException("AUTH_ACCOUNT_INACTIVE", null); }
    public static AuthException locked(Instant until) { return new AuthException("AUTH_ACCOUNT_LOCKED", until); }
    public static AuthException unauthenticated() { return new AuthException("AUTH_SESSION_EXPIRED", null); }
    public static AuthException superseded() { return new AuthException("AUTH_SUPERSEDED", null); }
}
