package com.its.backend.enums;

/** Summary of payment state kept on the booking itself (details live in the payments table). */
public enum BookingPaymentStatus {
    UNPAID,
    PAID,
    FAILED
}
