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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.nexalink.isp.identity.application.AuthException;

@RestControllerAdvice
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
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

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ApiErrorResponse> status(ResponseStatusException exception, HttpServletRequest request) {
        if (exception.getStatusCode() == HttpStatus.NOT_FOUND) {
            return response(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "Resource not found",
                    "The requested resource was not found.", List.of(), request);
        }
        return response(HttpStatus.valueOf(exception.getStatusCode().value()), "REQUEST_FAILED", "Request failed",
                "The request could not be completed.", List.of(), request);
    }

    @ExceptionHandler(AuthException.class)
    ResponseEntity<ApiErrorResponse> authentication(AuthException exception, HttpServletRequest request) {
        HttpStatus status = switch (exception.code()) {
            case "AUTH_INVALID_CREDENTIALS" -> HttpStatus.UNAUTHORIZED;
            case "AUTH_ACCOUNT_LOCKED" -> HttpStatus.LOCKED;
            case "AUTH_ACCOUNT_INACTIVE" -> HttpStatus.FORBIDDEN;
            default -> HttpStatus.UNAUTHORIZED;
        };
        String detail = switch (exception.code()) {
            case "AUTH_INVALID_CREDENTIALS" -> "Username or password incorrect.";
            case "AUTH_ACCOUNT_LOCKED" -> "The account is temporarily locked.";
            case "AUTH_ACCOUNT_INACTIVE" -> "The account is inactive.";
            default -> "The session is invalid or has expired.";
        };
        ResponseEntity<ApiErrorResponse> result = response(status, exception.code(), "Authentication failed",
                detail, List.of(), request);
        if (exception.lockedUntil() == null) return result;
        return ResponseEntity.status(status).header("X-Account-Locked-Until", exception.lockedUntil().toString())
                .body(result.getBody());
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
