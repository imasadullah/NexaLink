package com.nexalink.isp.identity;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public final class PasswordHasher {
    private static final int BCRYPT_COST = 12;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(BCRYPT_COST);

    public String hash(String password) {
        return encoder.encode(password);
    }

    public boolean matches(String password, String passwordHash) {
        return password != null && passwordHash != null && encoder.matches(password, passwordHash);
    }
}
