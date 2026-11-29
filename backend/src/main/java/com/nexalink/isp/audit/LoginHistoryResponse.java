package com.nexalink.isp.audit;

import java.time.Instant;

public record LoginHistoryResponse(Instant occurredAt, String usernameAttempted, Long userId,
                                   String result, String reason, Long sessionId) {}
