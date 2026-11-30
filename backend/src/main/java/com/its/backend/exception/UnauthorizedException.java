package com.its.backend.exception;

/** Mapped to HTTP 401 by GlobalExceptionHandler. */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
