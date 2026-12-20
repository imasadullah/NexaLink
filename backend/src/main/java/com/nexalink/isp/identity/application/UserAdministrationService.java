package com.nexalink.isp.identity.application;

import com.nexalink.isp.audit.AuditService;
import com.nexalink.isp.common.api.ApiErrorResponse;
import com.nexalink.isp.common.api.ApiValidationException;
import com.nexalink.isp.identity.PasswordHasher;
import com.nexalink.isp.identity.PasswordPolicy;
import com.nexalink.isp.security.AuthorizationRules;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.*;

@Service
public class UserAdministrationService {
    private static final String PASSWORD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%";
    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final PasswordHasher passwords;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public UserAdministrationService(JdbcTemplate jdbc, AuditService audit, PasswordHasher passwords, Clock clock) {
        this.jdbc = jdbc; this.audit = audit; this.passwords = passwords; this.clock = clock;
    }

    @Transactional
    public Created create(String actorPublicId, String username, String fullName, String phone, String email) {
        validate(username, fullName, phone, email);
        String normalized = username.trim().toLowerCase(Locale.ROOT);
        if (jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE username_normalized=?", Integer.class, normalized) > 0)
            throw conflict("Username is already in use.");
        Actor actor = actor(actorPublicId);
        String temporaryPassword = temporaryPassword(normalized);
        Timestamp now = Timestamp.from(clock.instant());
        String publicId = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO app_user (public_id,username,username_normalized,full_name,phone,email,password_hash,status,
                    must_change_password,password_changed_at,created_at,created_by,updated_at,updated_by)
                VALUES (?,?,?,?,?,?,?,'ACTIVE',TRUE,?,?,?,?,?)
                """, publicId, username.trim(), normalized, fullName.trim(), emptyToNull(phone), emptyToNull(email),
                passwords.hash(temporaryPassword), now, now, actor.id(), now, actor.id());
        audit.record(actor.id(), actor.username(), "USER_CREATED", "APP_USER", publicId,
                "Created user " + normalized, "SUCCESS");
        return new Created(publicId, temporaryPassword);
    }

    @Transactional
    public Updated update(String actorPublicId, String publicId, String username, String fullName, String phone,
                          String email, Integer version) {
        validate(username, fullName, phone, email);
        if (version == null || version < 0) throw validation("version", "REQUIRED", "A non-negative version is required.");
        Map<String,Object> target = lockUser(publicId);
        if (((Number) target.get("version")).intValue() != version) throw new ResponseStatusException(HttpStatus.CONFLICT, "User version is stale");
        String normalized = username.trim().toLowerCase(Locale.ROOT);
        long id = ((Number)target.get("id")).longValue();
        if (jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE username_normalized=? AND id<>?", Integer.class, normalized, id) > 0)
            throw conflict("Username is already in use.");
        Actor actor = actor(actorPublicId);
        Timestamp now = Timestamp.from(clock.instant());
        jdbc.update("UPDATE app_user SET username=?,username_normalized=?,full_name=?,phone=?,email=?,updated_at=?,updated_by=?,version=version+1 WHERE id=?",
                username.trim(), normalized, fullName.trim(), emptyToNull(phone), emptyToNull(email), now, actor.id(), id);
        boolean usernameChanged=!normalized.equals(((String)target.get("username")).toLowerCase(Locale.ROOT));
        if (usernameChanged) jdbc.update("UPDATE user_session SET ended_at=?,end_reason='USERNAME_CHANGED' WHERE user_id=? AND ended_at IS NULL",now,id);
        audit.record(actor.id(), actor.username(), usernameChanged?"USERNAME_CHANGED":"USER_UPDATED", "APP_USER", publicId, "Updated user profile", "SUCCESS");
        return new Updated(publicId, version + 1);
    }

    @Transactional
    public void setActive(String actorPublicId, String publicId, boolean active) {
        List<Long> activeOwners = active ? List.of() : lockActiveOwners();
        Map<String,Object> target = lockUser(publicId);
        long id = ((Number)target.get("id")).longValue();
        Actor actor = actor(actorPublicId);
        String next = active ? "ACTIVE" : "INACTIVE";
        if (next.equals(target.get("status"))) return;
        if (!active && activeOwners.size() <= 1 && activeOwners.contains(id))
            throw validation("user","LAST_OWNER_PROTECTED","At least one active Owner must remain.");
        Timestamp now = Timestamp.from(clock.instant());
        jdbc.update("UPDATE app_user SET status=?,updated_at=?,updated_by=?,version=version+1 WHERE id=?", next, now, actor.id(), id);
        if (!active) jdbc.update("UPDATE user_session SET ended_at=?,end_reason='DEACTIVATED' WHERE user_id=? AND ended_at IS NULL", now, id);
        audit.record(actor.id(), actor.username(), active ? "USER_ACTIVATED" : "USER_DEACTIVATED", "APP_USER", publicId,
                active ? "Activated user" : "Deactivated user", "SUCCESS");
    }

    @Transactional
    public void assignRoles(String actorPublicId, AuthService.Profile actorProfile, String publicId, List<String> roleIds) {
        if (roleIds == null) throw validation("roleIds", "REQUIRED", "Role IDs are required.");
        List<Long> activeOwners = lockActiveOwners();
        Map<String,Object> target = lockUser(publicId);
        long targetId = ((Number)target.get("id")).longValue();
        Actor actor = actor(actorPublicId);
        if (actor.id() == targetId) throw validation("roleIds", "SELF_ROLE_EDIT", "You cannot edit your own roles.");
        if (new HashSet<>(roleIds).size() != roleIds.size()) throw validation("roleIds", "DUPLICATE", "Role IDs must be unique.");
        List<Map<String,Object>> roles = new ArrayList<>();
        for (String roleId : roleIds) {
            List<Map<String,Object>> found = jdbc.queryForList("SELECT r.id,r.public_id,r.name,r.active FROM role r WHERE r.public_id=?", roleId);
            if (found.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Role not found");
            if (!Boolean.TRUE.equals(found.getFirst().get("active"))) throw conflict("Inactive roles cannot be assigned.");
            roles.add(found.getFirst());
        }
        boolean currentlyOwner=jdbc.queryForObject("SELECT COUNT(*) FROM user_role ur JOIN role r ON r.id=ur.role_id WHERE ur.user_id=? AND r.name='ISP Owner'",Integer.class,targetId)>0;
        boolean remainsOwner=roles.stream().anyMatch(role->"ISP Owner".equals(role.get("name")));
        if (currentlyOwner && !remainsOwner && "ACTIVE".equals(target.get("status"))
                && activeOwners.size() <= 1 && activeOwners.contains(targetId))
            throw validation("user","LAST_OWNER_PROTECTED","At least one active Owner must remain.");
        boolean owner = actorProfile.roles().contains("ISP Owner");
        Map<String,String> requestedPermissions = new HashMap<>();
        for (Map<String,Object> role : roles) jdbc.query("SELECT p.code,rp.data_scope FROM role_permission rp JOIN permission p ON p.id=rp.permission_id WHERE rp.role_id=?",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> requestedPermissions.merge(rs.getString(1),rs.getString(2),(a,b)->scopeRank(a)<=scopeRank(b)?a:b),role.get("id"));
        Set<String> held = actorProfile.permissions().stream().map(Permission::code).collect(java.util.stream.Collectors.toSet());
        if (!AuthorizationRules.mayGrant(held, requestedPermissions.keySet(), owner))
            throw validation("roleIds", "PERMISSION_ESCALATION", "You cannot assign roles with permissions you do not hold.");
        if (!owner) {
            Map<String,String> heldScopes=new HashMap<>();
            actorProfile.permissions().forEach(permission->heldScopes.merge(permission.code(),permission.scope(),(a,b)->scopeRank(a)<=scopeRank(b)?a:b));
            for (var permission:requestedPermissions.entrySet()) {
                String heldScope=heldScopes.get(permission.getKey());
                if (heldScope!=null && scopeRank(permission.getValue())<scopeRank(heldScope))
                    throw validation("roleIds","PERMISSION_ESCALATION","You cannot assign a role with a wider data scope than you hold.");
            }
        }
        Timestamp now = Timestamp.from(clock.instant());
        jdbc.update("DELETE FROM user_role WHERE user_id=?", targetId);
        for (Map<String,Object> role : roles) jdbc.update("INSERT INTO user_role (user_id,role_id,assigned_at,assigned_by) VALUES (?,?,?,?)",
                targetId, role.get("id"), now, actor.id());
        jdbc.update("UPDATE app_user SET role_version=role_version+1,version=version+1,updated_at=?,updated_by=? WHERE id=?", now, actor.id(), targetId);
        audit.record(actor.id(), actor.username(), "USER_ROLES_CHANGED", "APP_USER", publicId,
                "Updated user role assignments", "SUCCESS");
    }

    @Transactional
    public ResetPassword resetPassword(String actorPublicId, String publicId) {
        Map<String,Object> target = lockUser(publicId);
        long userId = ((Number) target.get("id")).longValue();
        Actor actor = actor(actorPublicId);
        String temporaryPassword = temporaryPassword(((String) target.get("username")).toLowerCase(Locale.ROOT));
        Timestamp now = Timestamp.from(clock.instant());
        jdbc.update("UPDATE app_user SET password_hash=?,must_change_password=TRUE,password_changed_at=?,failed_attempts=0,locked_until=NULL,consecutive_lockouts=0,updated_at=?,updated_by=?,version=version+1 WHERE id=?",
                passwords.hash(temporaryPassword), now, now, actor.id(), userId);
        jdbc.update("UPDATE user_session SET ended_at=?,end_reason='PASSWORD_RESET' WHERE user_id=? AND ended_at IS NULL", now, userId);
        audit.record(actor.id(), actor.username(), "USER_PASSWORD_RESET", "APP_USER", publicId,
                "Reset user password", "SUCCESS");
        return new ResetPassword(publicId, temporaryPassword);
    }

    @Transactional
    public void unlock(String actorPublicId, String publicId) {
        Map<String,Object> target = lockUser(publicId);
        long userId = ((Number) target.get("id")).longValue();
        Actor actor = actor(actorPublicId);
        Timestamp now = Timestamp.from(clock.instant());
        jdbc.update("UPDATE app_user SET failed_attempts=0,locked_until=NULL,consecutive_lockouts=0,updated_at=?,updated_by=?,version=version+1 WHERE id=?",
                now, actor.id(), userId);
        audit.record(actor.id(), actor.username(), "USER_UNLOCKED", "APP_USER", publicId,
                "Unlocked user account", "SUCCESS");
    }

    private String temporaryPassword(String username) {
        String configuredMinimum = jdbc.query("SELECT setting_value FROM system_setting WHERE setting_key=?",
                rs -> rs.next() ? rs.getString(1) : null, "security.password_min_length");
        int minimumLength = configuredMinimum == null ? 16 : Math.max(16, Integer.parseInt(configuredMinimum));
        int length = Math.max(24, minimumLength);
        PasswordPolicy policy = new PasswordPolicy();
        for (;;) {
            StringBuilder value = new StringBuilder(length);
            for (int i=0;i<length;i++) value.append(PASSWORD_CHARS.charAt(random.nextInt(PASSWORD_CHARS.length())));
            String candidate = value.toString();
            try {
                policy.validate(candidate, username, minimumLength);
                return candidate;
            } catch (IllegalArgumentException rejected) {
                // Generate another secret when it fails a current policy rule.
            }
        }
    }

    private Map<String,Object> lockUser(String publicId) {
        List<Map<String,Object>> rows = jdbc.queryForList("SELECT id,username,public_id,status,version FROM app_user WHERE public_id=? FOR UPDATE", publicId);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        return rows.getFirst();
    }
    private List<Long> lockActiveOwners() {
        return jdbc.query("SELECT u.id FROM app_user u JOIN user_role ur ON ur.user_id=u.id JOIN role r ON r.id=ur.role_id WHERE u.status='ACTIVE' AND r.name='ISP Owner' ORDER BY u.id FOR UPDATE",
                (rs, row) -> rs.getLong(1));
    }
    private Actor actor(String publicId) {
        List<Actor> rows = jdbc.query("SELECT id,username FROM app_user WHERE public_id=?", (rs,n)->new Actor(rs.getLong(1),rs.getString(2)), publicId);
        if (rows.isEmpty()) throw new IllegalStateException("Authenticated actor was not found");
        return rows.getFirst();
    }
    private static void validate(String username,String fullName,String phone,String email) {
        if (username==null || !username.trim().matches("[A-Za-z0-9._]{3,32}")) throw validation("username","INVALID_VALUE","Username must be 3–32 letters, digits, dots, or underscores.");
        if (fullName==null || fullName.isBlank() || fullName.trim().length()>100) throw validation("fullName","INVALID_VALUE","Full name is required and must be at most 100 characters.");
        if (phone!=null && phone.length()>15) throw validation("phone","INVALID_VALUE","Phone must be at most 15 characters.");
        if (email!=null && email.length()>150) throw validation("email","INVALID_VALUE","Email must be at most 150 characters.");
    }
    private static String emptyToNull(String value) { return value==null || value.isBlank()?null:value.trim(); }
    private static int scopeRank(String scope) { return switch(scope){case "ALL"->0;case "ASSIGNED"->1;case "OWN_CREATED"->2;default->3;}; }
    private static ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT,message); }
    private static ApiValidationException validation(String field,String code,String message) {
        return new ApiValidationException(List.of(new ApiErrorResponse.FieldError(field,code,message)));
    }
    private record Actor(long id,String username) {}
    public record Created(String publicId,String temporaryPassword) {}
    public record Updated(String publicId,int version) {}
    public record ResetPassword(String publicId,String temporaryPassword) {}
}
