package com.tinysecondhand.marketplace.common.error;

import java.time.Instant;
import java.util.List;

public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String code,
        String message,
        List<FieldError> fieldErrors,
        String requestId) {

    public record FieldError(String field, String message) {}
}
