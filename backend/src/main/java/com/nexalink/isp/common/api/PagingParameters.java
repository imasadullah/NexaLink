package com.nexalink.isp.common.api;

import java.util.List;
import java.util.Set;

/** Validated API list pagination and sort parameters per DOC-11 §1. */
public record PagingParameters(int page, int size, String sortField, Direction direction) {
    public enum Direction { ASC, DESC }

    public static PagingParameters of(int page, int size, String sort, Set<String> allowedSortFields) {
        if (page < 0) {
            throw invalid("page", "MIN_VALUE", "Page must be zero or greater.");
        }
        if (size < 1 || size > 100) {
            throw invalid("size", "OUT_OF_RANGE", "Page size must be between 1 and 100.");
        }
        String[] parts = sort == null || sort.isBlank() ? new String[0] : sort.split(",", -1);
        if (parts.length > 2 || (parts.length > 0 && parts[0].isBlank())) {
            throw invalid("sort", "INVALID_FORMAT", "Sort must be field,asc or field,desc.");
        }
        String field = parts.length == 0 ? null : parts[0];
        if (field != null && !allowedSortFields.contains(field)) {
            throw invalid("sort", "NOT_ALLOWED", "Sort field is not allowed.");
        }
        Direction direction = Direction.ASC;
        if (parts.length == 2) {
            if (parts[1].equalsIgnoreCase("desc")) {
                direction = Direction.DESC;
            } else if (!parts[1].equalsIgnoreCase("asc")) {
                throw invalid("sort", "INVALID_DIRECTION", "Sort direction must be asc or desc.");
            }
        }
        return new PagingParameters(page, size, field, direction);
    }

    private static ApiValidationException invalid(String field, String code, String message) {
        return new ApiValidationException(List.of(new ApiErrorResponse.FieldError(field, code, message)));
    }
}
