package com.example.customermanagement.exception;

import java.time.Instant;

public class ApiErrorResponse {

    private final Instant timestamp = Instant.now();
    private final String message;

    public ApiErrorResponse(String message) {
        this.message = message;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getMessage() {
        return message;
    }
}
