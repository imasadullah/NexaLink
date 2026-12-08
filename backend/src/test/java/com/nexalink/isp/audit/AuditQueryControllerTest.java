package com.nexalink.isp.audit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
class AuditQueryControllerTest {
    private static final Instant EARLIER = Instant.parse("2026-01-02T10:00:00Z");
    private static final Instant LATER = Instant.parse("2026-01-03T10:00:00Z");

    @Autowired JdbcTemplate jdbc;
    @Autowired AuditQueryController queries;
    private final String username = "aq" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);

    @BeforeEach
    void insertSyntheticHistory() {
        insertAudit(EARLIER, "USER_UPDATED", "SUCCESS");
        insertAudit(LATER, "USER_UPDATED", "SUCCESS");
        insertAudit(LATER, "LOGIN_FAILURE", "FAILED");
        insertLogin(EARLIER, "FAILED");
        insertLogin(LATER, "FAILED");
        jdbc.update("INSERT INTO login_history (username_attempted,user_id,result,reason,session_id,occurred_at) " +
                "VALUES (?,NULL,'SUCCESS',NULL,NULL,?)", username + "x", Timestamp.from(LATER));
    }

    @AfterEach
    void removeSyntheticHistory() {
        jdbc.update("DELETE FROM audit_log WHERE username = ?", username);
        jdbc.update("DELETE FROM login_history WHERE username_attempted IN (?, ?)", username, username + "x");
    }

    @Test
    void auditQueriesFilterAndPaginateInDescendingTimeOrder() {
        var first = queries.audit(0, 1, null, "USER_UPDATED", "APP_USER", "query test", EARLIER, LATER.plusSeconds(1));
        var second = queries.audit(1, 1, null, "USER_UPDATED", "APP_USER", "query test", EARLIER, LATER.plusSeconds(1));

        assertEquals(2, first.total());
        assertEquals(1, first.items().size());
        assertEquals(LATER, first.items().getFirst().occurredAt());
        assertEquals("USER_UPDATED", first.items().getFirst().action());
        assertEquals(1, second.items().size());
        assertEquals(EARLIER, second.items().getFirst().occurredAt());
        assertEquals(1, queries.audit(0, 20, null, "LOGIN_FAILURE", null, username, null, null).total());
        assertEquals(0, queries.audit(0, 20, UUID.randomUUID().toString(), null, null, null, null, null).total());
    }

    @Test
    void loginHistoryQueriesFilterAndPaginateInDescendingTimeOrder() {
        var first = queries.loginHistory(0, 1, null, "FAILED", EARLIER, LATER.plusSeconds(1));
        var second = queries.loginHistory(1, 1, null, "FAILED", EARLIER, LATER.plusSeconds(1));

        assertEquals(2, first.total());
        assertEquals(1, first.items().size());
        assertEquals(LATER, first.items().getFirst().occurredAt());
        assertEquals("FAILED", first.items().getFirst().result());
        assertEquals(1, second.items().size());
        assertEquals(EARLIER, second.items().getFirst().occurredAt());
        assertEquals(1, queries.loginHistory(0, 20, null, "SUCCESS", null, null).total());
        assertEquals(0, queries.loginHistory(0, 20, UUID.randomUUID().toString(), null, null, null).total());
    }

    private void insertAudit(Instant occurredAt, String action, String result) {
        jdbc.update("INSERT INTO audit_log (occurred_at,user_id,username,action,entity_type,entity_id,summary,details,result,correlation_id) " +
                        "VALUES (?,NULL,?,?,'APP_USER',NULL,'synthetic query test',NULL,?,?)", Timestamp.from(occurredAt), username,
                action, result, UUID.randomUUID().toString());
    }

    private void insertLogin(Instant occurredAt, String result) {
        jdbc.update("INSERT INTO login_history (username_attempted,user_id,result,reason,session_id,occurred_at) " +
                        "VALUES (?,NULL,?,NULL,NULL,?)", username, result, Timestamp.from(occurredAt));
    }
}
