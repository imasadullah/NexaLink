package com.nexalink.isp.identity.application;

import com.nexalink.isp.audit.AuditService;
import com.nexalink.isp.common.api.ApiErrorResponse;
import com.nexalink.isp.common.api.ApiValidationException;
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
    private record Actor(long id, String username) {}
}
