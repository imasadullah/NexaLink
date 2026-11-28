package com.nexalink.isp.common.api;

import java.time.Instant;
import java.util.List;

public record ApiErrorResponse(
        String type,
        String title,
        int status,
        String errorCode,
        String detail,
        List<FieldError> fieldErrors,
        String correlationId,
        Instant timestamp) {

    public record FieldError(String field, String code, String message) {
    }
}
