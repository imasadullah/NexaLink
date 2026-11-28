package com.nexalink.isp.audit;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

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
        jdbc.update("""
                INSERT INTO audit_log (occurred_at, user_id, username, action, entity_type, entity_id,
                    summary, details, result, correlation_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, NULL, ?, ?)
                """, Timestamp.from(clock.instant()), userId, username, action, entityType, entityId,
                summary, result, UUID.randomUUID().toString());
    }
}
