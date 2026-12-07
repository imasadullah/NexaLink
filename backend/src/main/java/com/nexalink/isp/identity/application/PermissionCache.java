package com.nexalink.isp.identity.application;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

@Component
public class PermissionCache {
    private final Map<Long, CachedPermissions> cache = new ConcurrentHashMap<>();

    public List<AuthService.Permission> get(long userId, long roleVersion,
                                             Supplier<List<AuthService.Permission>> loader) {
        CachedPermissions cached = cache.get(userId);
        if (cached == null || cached.roleVersion() != roleVersion) {
            List<AuthService.Permission> permissions = List.copyOf(loader.get());
            cached = new CachedPermissions(roleVersion, permissions);
            cache.put(userId, cached);
        }
        return List.copyOf(cached.permissions());
    }

    private record CachedPermissions(long roleVersion, List<AuthService.Permission> permissions) {}
}
