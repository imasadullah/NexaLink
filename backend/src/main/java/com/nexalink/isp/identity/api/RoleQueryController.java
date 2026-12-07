package com.nexalink.isp.identity.api;

import com.nexalink.isp.common.api.PagingParameters;
import com.nexalink.isp.security.RequiresPermission;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequestMapping("/api/v1/roles")
public class RoleQueryController {
    private static final Set<String> SORT_FIELDS = Set.of("name", "active", "systemRole", "version");
    private static final RowMapper<RoleSummary> SUMMARY_MAPPER = (rs, row) -> new RoleSummary(
            rs.getString("public_id"), rs.getString("name"), rs.getString("description"),
            rs.getBoolean("is_system"), rs.getBoolean("active"), rs.getInt("version"), rs.getLong("user_count"));
    private final JdbcTemplate jdbc;

    public RoleQueryController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping
    @RequiresPermission("user.view")
    public Page<RoleSummary> list(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String sort) {
        PagingParameters paging = PagingParameters.of(page, size, sort, SORT_FIELDS);
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM role", Long.class);
        String orderBy = sortColumn(paging.sortField()) + (paging.direction() == PagingParameters.Direction.DESC ? " DESC" : " ASC");
        List<RoleSummary> roles = jdbc.query("""
                SELECT r.public_id,r.name,r.description,r.is_system,r.active,r.version,
                       (SELECT COUNT(*) FROM user_role ur WHERE ur.role_id=r.id) AS user_count
                FROM role r ORDER BY %s, r.id LIMIT ? OFFSET ?
                """.formatted(orderBy), SUMMARY_MAPPER, paging.size(), (long) paging.page() * paging.size());
        return new Page<>(roles, page, size, total);
    }

    @GetMapping("/{publicId}")
    @RequiresPermission("user.view")
    public RoleDetail get(@PathVariable String publicId) {
        List<RoleSummary> rows = jdbc.query("""
                SELECT r.public_id,r.name,r.description,r.is_system,r.active,r.version,
                       (SELECT COUNT(*) FROM user_role ur WHERE ur.role_id=r.id) AS user_count
                FROM role r WHERE r.public_id=?
                """, SUMMARY_MAPPER, publicId);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Role not found");
        RoleSummary role = rows.getFirst();
        List<RolePermission> permissions = jdbc.query("""
                SELECT p.code,rp.data_scope FROM role_permission rp
                JOIN permission p ON p.id=rp.permission_id
                JOIN role r ON r.id=rp.role_id WHERE r.public_id=? ORDER BY p.code
                """, (rs, row) -> new RolePermission(rs.getString("code"), rs.getString("data_scope")), publicId);
        return new RoleDetail(role.publicId(), role.name(), role.description(), role.systemRole(), role.active(),
                role.version(), role.userCount(), permissions);
    }

    private static String sortColumn(String field) {
        if (field == null || field.equals("name")) return "r.name";
        return switch (field) {
            case "active" -> "r.active";
            case "systemRole" -> "r.is_system";
            case "version" -> "r.version";
            default -> throw new IllegalArgumentException("Unsupported role sort field");
        };
    }

    public record Page<T>(List<T> items, int page, int size, long total) {}
    public record RoleSummary(String publicId, String name, String description, boolean systemRole,
                              boolean active, int version, long userCount) {}
    public record RoleDetail(String publicId, String name, String description, boolean systemRole,
                             boolean active, int version, long userCount, List<RolePermission> permissions) {}
    public record RolePermission(String permissionCode, String dataScope) {}
}
