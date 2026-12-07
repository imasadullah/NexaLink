package com.nexalink.isp.identity.application;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PermissionCacheTest {
    @Test
    void reusesPermissionsForSameRoleVersionAndReloadsWhenVersionChanges() {
        PermissionCache cache = new PermissionCache();
        AtomicInteger loads = new AtomicInteger();
        List<AuthService.Permission> first = List.of(new AuthService.Permission("customer.view", "ALL"));
        List<AuthService.Permission> changed = List.of(new AuthService.Permission("audit.view", "ALL"));

        List<AuthService.Permission> initial = cache.get(7L, 1L, () -> {
            loads.incrementAndGet();
            return first;
        });
        List<AuthService.Permission> reused = cache.get(7L, 1L, () -> {
            loads.incrementAndGet();
            return changed;
        });
        List<AuthService.Permission> refreshed = cache.get(7L, 2L, () -> {
            loads.incrementAndGet();
            return changed;
        });

        assertEquals(first, initial);
        assertEquals(first, reused);
        assertEquals(changed, refreshed);
        assertThrows(UnsupportedOperationException.class,
                () -> initial.add(new AuthService.Permission("role.manage", "ALL")));
        assertEquals(2, loads.get());
    }
}
