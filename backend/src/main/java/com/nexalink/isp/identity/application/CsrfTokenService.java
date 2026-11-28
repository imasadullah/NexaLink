package com.nexalink.isp.identity.application;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;

@Component
public final class CsrfTokenService {
    private final SecureRandom secureRandom = new SecureRandom();

    public String generate() {
        byte[] token = new byte[32];
        secureRandom.nextBytes(token);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(token);
    }
}
