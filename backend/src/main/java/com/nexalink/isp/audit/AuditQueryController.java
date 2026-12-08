package com.nexalink.isp.audit;

import com.nexalink.isp.common.api.PagingParameters;
import com.nexalink.isp.security.RequiresPermission;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Set;

@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequestMapping("/api/v1")
public class AuditQueryController {
    private final JdbcTemplate jdbc;

    public AuditQueryController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping("/audit-logs")
    @RequiresPermission("audit.view")
    public Page<AuditEntryResponse> audit(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String userId,
            @RequestParam(required = false) String action, @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to) {
        PagingParameters paging = PagingParameters.of(page, size, null, Set.of());
        String where = " WHERE (? IS NULL OR user_id=(SELECT id FROM app_user WHERE public_id=?)) AND " +
                "(? IS NULL OR action = ?) AND (? IS NULL OR entity_type = ?) AND " +
                "(? IS NULL OR username LIKE ? OR action LIKE ? OR entity_type LIKE ? OR entity_id LIKE ? OR summary LIKE ?) AND " +
                "(? IS NULL OR occurred_at >= ?) AND (? IS NULL OR occurred_at < ?)";
        String query = q == null ? null : "%" + q.trim() + "%";
        Object[] filters = {userId, userId, action, action, entityType, entityType,
                q, query, query, query, query, query, from, timestamp(from), to, timestamp(to)};
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM audit_log" + where, Long.class, filters);
        List<AuditEntryResponse> rows = jdbc.query("SELECT occurred_at,user_id,username,action,entity_type,entity_id,summary,result,correlation_id FROM audit_log" +
                where + " ORDER BY occurred_at DESC,id DESC LIMIT ? OFFSET ?", (rs, n) -> new AuditEntryResponse(
                rs.getTimestamp("occurred_at").toInstant(), (Long) rs.getObject("user_id"), rs.getString("username"),
                rs.getString("action"), rs.getString("entity_type"), rs.getString("entity_id"), rs.getString("summary"),
                rs.getString("result"), rs.getString("correlation_id")), withPage(filters, paging));
        return new Page<>(rows, page, size, total);
    }

    @GetMapping("/login-history")
    @RequiresPermission("audit.view")
    public Page<LoginHistoryResponse> loginHistory(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String userId,
            @RequestParam(required = false) String result, @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to) {
        PagingParameters paging = PagingParameters.of(page, size, null, Set.of());
        String where = " WHERE (? IS NULL OR user_id=(SELECT id FROM app_user WHERE public_id=?)) AND (? IS NULL OR result = ?) AND " +
                "(? IS NULL OR occurred_at >= ?) AND (? IS NULL OR occurred_at < ?)";
        Object[] filters = {userId, userId, result, result, from, timestamp(from), to, timestamp(to)};
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM login_history" + where, Long.class, filters);
        List<LoginHistoryResponse> rows = jdbc.query("SELECT occurred_at,username_attempted,user_id,result,reason,session_id FROM login_history" +
                where + " ORDER BY occurred_at DESC,id DESC LIMIT ? OFFSET ?", (rs, n) -> new LoginHistoryResponse(
                rs.getTimestamp("occurred_at").toInstant(), rs.getString("username_attempted"), (Long) rs.getObject("user_id"),
                rs.getString("result"), rs.getString("reason"), (Long) rs.getObject("session_id")), withPage(filters, paging));
        return new Page<>(rows, page, size, total);
    }

    private static Timestamp timestamp(Instant value) { return value == null ? null : Timestamp.from(value); }
    private static Object[] withPage(Object[] filters, PagingParameters paging) {
        Object[] args = java.util.Arrays.copyOf(filters, filters.length + 2);
        args[filters.length] = paging.size();
        args[filters.length + 1] = (long) paging.page() * paging.size();
        return args;
    }
    public record Page<T>(List<T> items, int page, int size, long total) {}
}
