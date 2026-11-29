package com.nexalink.isp.audit;

import java.time.Instant;

public record AuditEntryResponse(Instant occurredAt, Long userId, String username, String action,
                                 String entityType, String entityId, String summary, String result,
                                 String correlationId) {}
