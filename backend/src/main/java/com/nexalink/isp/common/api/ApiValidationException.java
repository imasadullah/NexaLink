package com.nexalink.isp.common.api;

import java.util.List;

public class ApiValidationException extends RuntimeException {
    private final List<ApiErrorResponse.FieldError> fieldErrors;

    public ApiValidationException(List<ApiErrorResponse.FieldError> fieldErrors) {
        super("Request validation failed");
        this.fieldErrors = List.copyOf(fieldErrors);
    }

    public List<ApiErrorResponse.FieldError> fieldErrors() {
        return fieldErrors;
    }
}
