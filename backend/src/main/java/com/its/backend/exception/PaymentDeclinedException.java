package com.its.backend.exception;

/** The (dummy) payment was declined or could not be verified. Mapped to HTTP 402 by GlobalExceptionHandler. */
public class PaymentDeclinedException extends RuntimeException {
    public PaymentDeclinedException(String message) {
        super(message);
    }
}
