package com.its.backend.enums;

/** Status of one payment attempt. */
public enum PaymentStatus {
    CREATED,   // order created, waiting for the customer to pay
    SUCCESS,   // gateway confirmed AND our server verified the signature
    FAILED     // declined or verification failed
}
