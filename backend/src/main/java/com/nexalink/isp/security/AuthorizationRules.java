package com.nexalink.isp.security;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Pure service-level checks shared by role and user administration use cases. */
public final class AuthorizationRules {
    private AuthorizationRules() {}

    public static boolean mayGrant(Set<String> held, Set<String> requested, boolean owner) {
        return owner || held.containsAll(requested);
    }

    public static boolean mayEditRoles(String actorUserId, String targetUserId) {
        return actorUserId == null || !actorUserId.equals(targetUserId);
    }

    public static boolean mayEditRolePermissions(boolean actorHoldsRole) { return !actorHoldsRole; }

    public static boolean mayModifyRole(boolean protectedRole) { return !protectedRole; }

    public static List<String> missingDependencies(Set<String> requested, Set<String> seededCodes) {
        List<String> missing = new ArrayList<>();
        for (String code : requested) {
            String dependency = switch (code) {
                case "payment.proof.upload" -> "payment.view";
                case "receipt.reprint" -> "receipt.print";
                default -> {
                    int dot = code.indexOf('.');
                    String view = dot < 0 ? "" : code.substring(0, dot + 1) + "view";
                    yield dot > 0 && seededCodes.contains(view) && !code.equals(view) ? view : null;
                }
            };
            if (dependency != null && !requested.contains(dependency)) missing.add(dependency);
        }
        missing.sort(String::compareTo);
        return List.copyOf(missing);
    }
}
