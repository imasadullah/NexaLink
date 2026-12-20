package com.nexalink.isp.identity.application;

import com.nexalink.isp.audit.AuditService;
import com.nexalink.isp.common.api.ApiErrorResponse;
import com.nexalink.isp.common.api.ApiValidationException;
import com.nexalink.isp.security.AuthorizationRules;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;

@Service
public class RoleAdministrationService {
    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final Clock clock;

    public RoleAdministrationService(JdbcTemplate jdbc, AuditService audit, Clock clock) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public Mutation create(String actorPublicId, String name, String description) {
        validate(name, description);
        String roleName = name.trim();
        if (nameReservedOrUsed(roleName, null)) throw conflict("Role name is already in use or reserved.");
        Actor actor = actor(actorPublicId);
        Timestamp now = Timestamp.from(clock.instant());
        String publicId = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO role (public_id,name,description,is_system,is_protected,active,created_at,created_by,updated_at,updated_by)
                VALUES (?,?,?,FALSE,FALSE,TRUE,?,?,?,?)
                """, publicId, roleName, description, now, actor.id(), now, actor.id());
        audit.record(actor.id(), actor.username(), "ROLE_CREATED", "ROLE", publicId,
                "Created role " + roleName, "SUCCESS");
        return new Mutation(publicId, 0);
    }

    @Transactional
    public Mutation update(String actorPublicId, String publicId, String name, String description,
                           Boolean active, Integer version) {
        validate(name, description);
        if (active == null) throw validation("active", "REQUIRED", "Active is required.");
        if (version == null || version < 0) throw validation("version", "REQUIRED", "A non-negative version is required.");
        Map<String, Object> role = lockRole(publicId);
        int currentVersion = ((Number) role.get("version")).intValue();
        if (currentVersion != version) throw new ResponseStatusException(HttpStatus.CONFLICT, "Role version is stale");
        String currentName = (String) role.get("name");
        String nextName = name.trim();
        if (Boolean.TRUE.equals(role.get("is_system")) && !Objects.equals(currentName, nextName)) {
            throw conflict("System role names cannot be changed.");
        }
        if (Boolean.TRUE.equals(role.get("active")) && !active) {
            if (Boolean.TRUE.equals(role.get("is_protected"))) {
                throw conflict("The protected Owner role must remain active.");
            }
            Integer assignments = jdbc.queryForObject("SELECT COUNT(*) FROM user_role WHERE role_id=?",
                    Integer.class, ((Number) role.get("id")).longValue());
            if (assignments != null && assignments > 0) {
                throw conflict("A role assigned to a user can only be deactivated after reassignment.");
            }
        }
        if (!Objects.equals(currentName, nextName) && nameReservedOrUsed(nextName, ((Number) role.get("id")).longValue())) {
            throw conflict("Role name is already in use or reserved.");
        }
        Actor actor = actor(actorPublicId);
        Timestamp now = Timestamp.from(clock.instant());
        long roleId = ((Number) role.get("id")).longValue();
        jdbc.update("UPDATE role SET name=?,description=?,active=?,updated_at=?,updated_by=?,version=version+1 WHERE id=?",
                nextName, description, active, now, actor.id(), roleId);
        bumpAssignedUsers(roleId);
        audit.record(actor.id(), actor.username(), "ROLE_UPDATED", "ROLE", publicId,
                "Updated role " + nextName, "SUCCESS");
        return new Mutation(publicId, currentVersion + 1);
    }

    @Transactional
    public void delete(String actorPublicId, String publicId) {
        Map<String, Object> role = lockRole(publicId);
        long roleId = ((Number) role.get("id")).longValue();
        if (Boolean.TRUE.equals(role.get("is_system"))) throw conflict("System roles cannot be deleted.");
        Integer assignments = jdbc.queryForObject("SELECT COUNT(*) FROM user_role WHERE role_id=?", Integer.class, roleId);
        if (assignments != null && assignments > 0) throw conflict("A role assigned to a user cannot be deleted.");
        Actor actor = actor(actorPublicId);
        jdbc.update("DELETE FROM role_permission WHERE role_id=?", roleId);
        jdbc.update("DELETE FROM role WHERE id=?", roleId);
        audit.record(actor.id(), actor.username(), "ROLE_DELETED", "ROLE", publicId,
                "Deleted role " + role.get("name"), "SUCCESS");
    }

    @Transactional
    public Mutation setPermissions(String actorPublicId, AuthService.Profile actorProfile, String publicId,
                                   List<PermissionAssignment> assignments, Integer version) {
        if (version == null || version < 0) throw validation("version", "REQUIRED", "A non-negative version is required.");
        if (assignments == null) throw validation("permissions", "REQUIRED", "Permissions are required.");
        Map<String, Object> role = lockRole(publicId);
        long roleId = ((Number) role.get("id")).longValue();
        int currentVersion = ((Number) role.get("version")).intValue();
        if (currentVersion != version) throw new ResponseStatusException(HttpStatus.CONFLICT, "Role version is stale");
        long actorId = jdbc.queryForObject("SELECT id FROM app_user WHERE public_id=?", Long.class, actorPublicId);
        boolean actorHoldsRole = jdbc.queryForObject("SELECT COUNT(*) FROM user_role WHERE user_id=? AND role_id=?", Integer.class, actorId, roleId) > 0;
        if (!AuthorizationRules.mayEditRolePermissions(actorHoldsRole)) {
            throw conflict("You cannot edit permissions for a role you hold.");
        }

        Set<String> codes = new HashSet<>();
        for (int i = 0; i < assignments.size(); i++) {
            PermissionAssignment assignment = assignments.get(i);
            if (assignment == null || assignment.permissionCode() == null || assignment.permissionCode().isBlank()) {
                throw validation("permissions[" + i + "].permissionCode", "REQUIRED", "Permission code is required.");
            }
            String scope = assignment.dataScope();
            if (scope == null || !Set.of("ALL", "ASSIGNED", "OWN_CREATED").contains(scope)) {
                throw validation("permissions[" + i + "].dataScope", "INVALID_VALUE", "Data scope is invalid.");
            }
            if (!codes.add(assignment.permissionCode())) {
                throw validation("permissions[" + i + "].permissionCode", "DUPLICATE", "Permission codes must be unique.");
            }
        }
        Set<String> seededCodes = new HashSet<>(jdbc.queryForList("SELECT code FROM permission", String.class));
        if (!seededCodes.containsAll(codes)) {
            throw validation("permissions", "UNKNOWN_PERMISSION", "One or more permission codes are unknown.");
        }
        if (Boolean.TRUE.equals(role.get("is_protected"))) {
            Set<String> protectedCodes = new HashSet<>(jdbc.queryForList(
                    "SELECT code FROM permission WHERE code IN ('user.manage','role.manage') OR code LIKE 'backup.%'", String.class));
            if (!codes.containsAll(protectedCodes)) throw conflict("Protected Owner permissions cannot be removed.");
        }
        List<String> missing = AuthorizationRules.missingDependencies(codes, seededCodes);
        if (!missing.isEmpty()) throw validation("permissions", "MISSING_DEPENDENCY", "Required permissions are missing: " + String.join(", ", missing));

        boolean owner = actorProfile.roles().contains("ISP Owner");
        Set<String> held = actorProfile.permissions().stream().map(Permission::code).collect(java.util.stream.Collectors.toSet());
        if (!AuthorizationRules.mayGrant(held, codes, owner)) {
            throw validation("permissions", "PERMISSION_ESCALATION", "You cannot grant a permission you do not hold.");
        }
        if (!owner) {
            Map<String, String> heldScopes = actorProfile.permissions().stream().collect(java.util.stream.Collectors.toMap(
                    Permission::code, Permission::scope, (a, b) -> scopeRank(a) <= scopeRank(b) ? a : b));
            for (PermissionAssignment assignment : assignments) {
                String heldScope = heldScopes.get(assignment.permissionCode());
                if (heldScope != null && scopeRank(assignment.dataScope()) < scopeRank(heldScope)) {
                    throw validation("permissions", "PERMISSION_ESCALATION", "You cannot grant a wider data scope than you hold.");
                }
            }
        }

        Actor actor = actor(actorPublicId);
        jdbc.update("DELETE FROM role_permission WHERE role_id=?", roleId);
        for (PermissionAssignment assignment : assignments) {
            jdbc.update("INSERT INTO role_permission (role_id,permission_id,data_scope) SELECT ?,id,? FROM permission WHERE code=?",
                    roleId, assignment.dataScope(), assignment.permissionCode());
        }
        Timestamp now = Timestamp.from(clock.instant());
        jdbc.update("UPDATE role SET updated_at=?,updated_by=?,version=version+1 WHERE id=?", now, actor.id(), roleId);
        bumpAssignedUsers(roleId);
        audit.record(actor.id(), actor.username(), "ROLE_PERMISSIONS_CHANGED", "ROLE", publicId,
                "Updated permissions for role " + role.get("name") + " (" + assignments.size() + " permissions)", "SUCCESS");
        return new Mutation(publicId, currentVersion + 1);
    }

    @Transactional
    public Mutation resetToDefault(String actorPublicId, AuthService.Profile actorProfile, String publicId) {
        Map<String, Object> role = lockRole(publicId);
        if (!Boolean.TRUE.equals(role.get("is_system"))) throw conflict("Only system roles have default permissions.");
        long roleId = ((Number) role.get("id")).longValue();
        int currentVersion = ((Number) role.get("version")).intValue();
        long actorId = jdbc.queryForObject("SELECT id FROM app_user WHERE public_id=?", Long.class, actorPublicId);
        boolean actorHoldsRole = jdbc.queryForObject("SELECT COUNT(*) FROM user_role WHERE user_id=? AND role_id=?",
                Integer.class, actorId, roleId) > 0;
        if (!AuthorizationRules.mayEditRolePermissions(actorHoldsRole)) {
            throw conflict("You cannot edit permissions for a role you hold.");
        }

        List<PermissionAssignment> defaults = jdbc.query("SELECT p.code,d.data_scope FROM role_permission_default d "
                        + "JOIN permission p ON p.id=d.permission_id WHERE d.role_id=? ORDER BY p.code",
                (rs, row) -> new PermissionAssignment(rs.getString("code"), rs.getString("data_scope")), roleId);
        if (defaults.isEmpty()) throw conflict("Default permissions are unavailable for this system role.");
        Set<String> codes = defaults.stream().map(PermissionAssignment::permissionCode)
                .collect(java.util.stream.Collectors.toSet());
        boolean owner = actorProfile.roles().contains("ISP Owner");
        Set<String> held = actorProfile.permissions().stream().map(Permission::code)
                .collect(java.util.stream.Collectors.toSet());
        if (!AuthorizationRules.mayGrant(held, codes, owner)) {
            throw validation("permissions", "PERMISSION_ESCALATION", "You cannot grant a permission you do not hold.");
        }
        if (!owner) {
            Map<String, String> heldScopes = actorProfile.permissions().stream().collect(java.util.stream.Collectors.toMap(
                    Permission::code, Permission::scope, (a, b) -> scopeRank(a) <= scopeRank(b) ? a : b));
            for (PermissionAssignment assignment : defaults) {
                String heldScope = heldScopes.get(assignment.permissionCode());
                if (heldScope != null && scopeRank(assignment.dataScope()) < scopeRank(heldScope)) {
                    throw validation("permissions", "PERMISSION_ESCALATION", "You cannot grant a wider data scope than you hold.");
                }
            }
        }

        Actor actor = actor(actorPublicId);
        Timestamp now = Timestamp.from(clock.instant());
        jdbc.update("DELETE FROM role_permission WHERE role_id=?", roleId);
        jdbc.update("INSERT INTO role_permission (role_id,permission_id,data_scope) "
                + "SELECT role_id,permission_id,data_scope FROM role_permission_default WHERE role_id=?", roleId);
        jdbc.update("UPDATE role SET updated_at=?,updated_by=?,version=version+1 WHERE id=?", now, actor.id(), roleId);
        bumpAssignedUsers(roleId);
        audit.record(actor.id(), actor.username(), "ROLE_PERMISSIONS_RESET", "ROLE", publicId,
                "Reset permissions for role " + role.get("name") + " to defaults", "SUCCESS");
        return new Mutation(publicId, currentVersion + 1);
    }

    private static int scopeRank(String scope) {
        return switch (scope) { case "ALL" -> 0; case "ASSIGNED" -> 1; case "OWN_CREATED" -> 2; default -> 3; };
    }

    private Map<String, Object> lockRole(String publicId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT id,public_id,name,is_system,is_protected,active,version FROM role WHERE public_id=? FOR UPDATE", publicId);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Role not found");
        return rows.getFirst();
    }

    private boolean nameReservedOrUsed(String name, Long exceptRoleId) {
        Integer count = exceptRoleId == null
                ? jdbc.queryForObject("SELECT COUNT(*) FROM role WHERE name=?", Integer.class, name)
                : jdbc.queryForObject("SELECT COUNT(*) FROM role WHERE name=? AND id<>?", Integer.class, name, exceptRoleId);
        return count != null && count > 0;
    }

    private void bumpAssignedUsers(long roleId) {
        jdbc.update("UPDATE app_user u JOIN user_role ur ON ur.user_id=u.id SET u.role_version=u.role_version+1 WHERE ur.role_id=?", roleId);
    }

    private Actor actor(String publicId) {
        List<Actor> rows = jdbc.query("SELECT id,username FROM app_user WHERE public_id=?",
                (rs, row) -> new Actor(rs.getLong("id"), rs.getString("username")), publicId);
        if (rows.isEmpty()) throw new IllegalStateException("Authenticated actor was not found");
        return rows.getFirst();
    }

    private static void validate(String name, String description) {
        if (name == null || name.isBlank() || name.trim().length() > 80) {
            throw validation("name", "INVALID_VALUE", "Name is required and must be at most 80 characters.");
        }
        if (description != null && description.length() > 300) {
            throw validation("description", "INVALID_VALUE", "Description must be at most 300 characters.");
        }
    }

    private static ResponseStatusException conflict(String detail) {
        return new ResponseStatusException(HttpStatus.CONFLICT, detail);
    }

    private static ApiValidationException validation(String field, String code, String message) {
        return new ApiValidationException(List.of(new ApiErrorResponse.FieldError(field, code, message)));
    }

    public record Mutation(String publicId, int version) {}
    public record PermissionAssignment(String permissionCode, String dataScope) {}
    private record Actor(long id, String username) {}
}
