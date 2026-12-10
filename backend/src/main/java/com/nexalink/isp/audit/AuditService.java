package com.nexalink.isp.audit;

import com.nexalink.isp.common.api.RequestSecurityFilter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.UUID;

/** Writes append-only audit entries using the caller's database transaction. */
@Service
public class AuditService {
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public AuditService(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public void record(Long userId, String username, String action, String entityType,
                       String entityId, String summary, String result) {
        String correlationId = correlationId();
        jdbc.update("""
                INSERT INTO audit_log (occurred_at, user_id, username, action, entity_type, entity_id,
                    summary, details, result, correlation_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, NULL, ?, ?)
                """, Timestamp.from(clock.instant()), userId, username, action, entityType, entityId,
                summary, result, correlationId);
    }

    private String correlationId() {
        var attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            Object value = servletAttributes.getRequest().getAttribute(
                    RequestSecurityFilter.CORRELATION_ID_ATTRIBUTE);
            if (value instanceof String id && !id.isBlank()) {
                return id;
            }
        }
        return UUID.randomUUID().toString();
    }
}
