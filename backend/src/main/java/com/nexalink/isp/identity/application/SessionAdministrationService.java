package com.nexalink.isp.identity.application;

import com.nexalink.isp.audit.AuditService;
import com.nexalink.isp.common.api.PagingParameters;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class SessionAdministrationService {
    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final Clock clock;

    public SessionAdministrationService(JdbcTemplate jdbc, AuditService audit, Clock clock) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page list(int page, int size) {
        PagingParameters paging = PagingParameters.of(page, size, null, java.util.Set.of());
        Timestamp now = Timestamp.from(clock.instant());
        String active = " FROM user_session s JOIN app_user u ON u.id=s.user_id "
                + "WHERE s.ended_at IS NULL AND s.idle_expires_at>? AND s.absolute_expires_at>? AND u.status='ACTIVE'";
        long total = jdbc.queryForObject("SELECT COUNT(*)" + active, Long.class, now, now);
        List<SessionSummary> sessions = jdbc.query("SELECT s.public_id AS session_public_id,u.public_id AS account_public_id,u.username,u.full_name,"
                        + "s.created_at,s.last_activity_at,s.idle_expires_at,s.absolute_expires_at" + active
                        + " ORDER BY s.created_at DESC,s.id DESC LIMIT ? OFFSET ?",
                (rs, row) -> new SessionSummary(rs.getString("session_public_id"), rs.getString("account_public_id"),
                        rs.getString("username"), rs.getString("full_name"), instant(rs.getTimestamp("created_at")),
                        instant(rs.getTimestamp("last_activity_at")), instant(rs.getTimestamp("idle_expires_at")),
                        instant(rs.getTimestamp("absolute_expires_at"))), now, now, paging.size(), (long) paging.page() * paging.size());
        return new Page(sessions, page, size, total);
    }

    @Transactional
    public void end(String actorPublicId, String sessionPublicId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT s.id,s.user_id,s.ended_at,u.username FROM user_session s "
                + "JOIN app_user u ON u.id=s.user_id WHERE s.public_id=? FOR UPDATE", sessionPublicId);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Session not found");
        Map<String, Object> session = rows.getFirst();
        if (session.get("ended_at") != null) throw new ResponseStatusException(HttpStatus.CONFLICT, "Session has already ended");

        long sessionId = ((Number) session.get("id")).longValue();
        long targetUserId = ((Number) session.get("user_id")).longValue();
        Actor actor = actor(actorPublicId);
        Timestamp now = Timestamp.from(clock.instant());
        jdbc.update("UPDATE user_session SET ended_at=?,end_reason='FORCED_END' WHERE id=?", now, sessionId);
        jdbc.update("INSERT INTO login_history (username_attempted,user_id,result,reason,session_id,occurred_at) "
                        + "SELECT username_normalized,id,'FORCED_END','OWNER_FORCED_END',?,? FROM app_user WHERE id=?",
                sessionId, now, targetUserId);
        audit.record(actor.id(), actor.username(), "SESSION_FORCE_END", "USER_SESSION", sessionPublicId,
                "Force-ended session for " + session.get("username"), "SUCCESS");
    }

    private Actor actor(String publicId) {
        List<Actor> rows = jdbc.query("SELECT id,username FROM app_user WHERE public_id=?",
                (rs, row) -> new Actor(rs.getLong("id"), rs.getString("username")), publicId);
        if (rows.isEmpty()) throw new IllegalStateException("Authenticated actor was not found");
        return rows.getFirst();
    }

    private static Instant instant(Timestamp timestamp) { return timestamp == null ? null : timestamp.toInstant(); }

    public record Page(List<SessionSummary> items, int page, int size, long total) { }
    public record SessionSummary(String publicId, String userPublicId, String username, String fullName,
                                 Instant loginAt, Instant lastActivityAt, Instant idleExpiresAt,
                                 Instant absoluteExpiresAt) { }
    private record Actor(long id, String username) { }
}
