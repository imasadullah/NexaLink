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
        List<Permission> first = List.of(new Permission("customer.view", "ALL"));
        List<Permission> changed = List.of(new Permission("audit.view", "ALL"));

        List<Permission> initial = cache.get(7L, 1L, () -> {
            loads.incrementAndGet();
            return first;
        });
        List<Permission> reused = cache.get(7L, 1L, () -> {
            loads.incrementAndGet();
            return changed;
        });
        List<Permission> refreshed = cache.get(7L, 2L, () -> {
            loads.incrementAndGet();
            return changed;
        });

        assertEquals(first, initial);
        assertEquals(first, reused);
        assertEquals(changed, refreshed);
        assertThrows(UnsupportedOperationException.class,
                () -> initial.add(new Permission("role.manage", "ALL")));
        assertEquals(2, loads.get());
    }
}
