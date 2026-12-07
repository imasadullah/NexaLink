package com.nexalink.isp.security;

import com.nexalink.isp.identity.application.AuthService;
import com.nexalink.isp.identity.application.Permission;

import java.util.Comparator;
import java.util.List;

public final class CurrentUser {
    private final AuthService.Profile profile;

    public CurrentUser(AuthService.Profile profile) { this.profile = profile; }

    public boolean has(String code) { return profile.permissions().stream().anyMatch(p -> p.code().equals(code)); }

    public String scopeOf(String code) {
        return profile.permissions().stream().filter(p -> p.code().equals(code))
                .map(Permission::scope)
                .min(Comparator.comparingInt(CurrentUser::scopeRank)).orElse(null);
    }

    public String employeeId() { return profile.employeeId(); }
    public String userId() { return profile.id(); }

    private static int scopeRank(String scope) {
        return switch (scope) { case "ALL" -> 0; case "ASSIGNED" -> 1; case "OWN_CREATED" -> 2; default -> 3; };
    }
}
