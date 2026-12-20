package com.nexalink.isp.identity.api;

import com.nexalink.isp.security.RequiresPermission;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequestMapping("/api/v1/permissions")
public class PermissionQueryController {
    private final JdbcTemplate jdbc;

    public PermissionQueryController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    @RequiresPermission("role.manage")
    public PermissionCatalogue list() {
        List<PermissionRow> rows = jdbc.query("SELECT area,code,description FROM permission ORDER BY area,code",
                (rs, row) -> new PermissionRow(rs.getString("area"), rs.getString("code"), rs.getString("description")));
        Map<String, List<PermissionSummary>> grouped = new LinkedHashMap<>();
        for (PermissionRow row : rows) {
            grouped.computeIfAbsent(row.area(), ignored -> new ArrayList<>())
                    .add(new PermissionSummary(row.code(), row.description()));
        }
        List<PermissionArea> areas = grouped.entrySet().stream()
                .map(entry -> new PermissionArea(entry.getKey(), List.copyOf(entry.getValue())))
                .toList();
        return new PermissionCatalogue(areas);
    }

    public record PermissionCatalogue(List<PermissionArea> areas) { }
    public record PermissionArea(String area, List<PermissionSummary> permissions) { }
    public record PermissionSummary(String code, String description) { }
    private record PermissionRow(String area, String code, String description) { }
}
