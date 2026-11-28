package com.nexalink.isp.common.api;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestControllerAdvice
public class ApiExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private final Clock clock;

    public ApiExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler({ApiValidationException.class, MethodArgumentNotValidException.class})
    ResponseEntity<ApiErrorResponse> validation(Exception exception, HttpServletRequest request) {
        List<ApiErrorResponse.FieldError> fields;
        if (exception instanceof ApiValidationException invalid) {
            fields = invalid.fieldErrors();
        } else {
            MethodArgumentNotValidException invalid = (MethodArgumentNotValidException) exception;
            fields = invalid.getBindingResult().getFieldErrors().stream()
                    .map(error -> new ApiErrorResponse.FieldError(error.getField(),
                            error.getCode() == null ? "INVALID_VALUE" : error.getCode(),
                            "The value is invalid."))
                    .toList();
        }
        return response(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Validation failed",
                "One or more fields are invalid.", fields, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiErrorResponse> malformedRequest(HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "Malformed request",
                "The request body is invalid.", List.of(), request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiErrorResponse> unexpected(Exception exception, HttpServletRequest request) {
        String correlationId = correlationId(request);
        LOGGER.error("Unhandled request error correlationId={}", correlationId, exception);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Internal error",
                "An unexpected error occurred.", List.of(), request);
    }

    private ResponseEntity<ApiErrorResponse> response(HttpStatus status, String code, String title,
                                                       String detail, List<ApiErrorResponse.FieldError> fields,
                                                       HttpServletRequest request) {
        String correlationId = correlationId(request);
        ApiErrorResponse body = new ApiErrorResponse("https://isp.local/errors/" + code, title,
                status.value(), code, detail, fields, correlationId, Instant.now(clock));
        return ResponseEntity.status(status).body(body);
    }

    private String correlationId(HttpServletRequest request) {
        Object value = request.getAttribute(RequestSecurityFilter.CORRELATION_ID_ATTRIBUTE);
        return value instanceof String id ? id : UUID.randomUUID().toString();
    }
}
