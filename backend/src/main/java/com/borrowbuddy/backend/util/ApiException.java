package com.borrowbuddy.backend.util;

/**
 * Typed service exception mapped to HTTP status codes in servlets.
 */
public class ApiException extends Exception {
    private final int statusCode;

    public ApiException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
