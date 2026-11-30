package com.its.backend.enums;

public enum NotificationType {
    CENTER_SUBMITTED,     // admin: a partner submitted a center for approval
    CENTER_APPROVED,
    CENTER_REJECTED,
    REQUEST_RECEIVED,     // partner: a client applied
    REQUEST_APPROVED,
    REQUEST_REJECTED,
    PAYMENT_SUCCESS,
    PAYMENT_FAILED,
    BOOKING_RECEIVED,     // partner: a booking was confirmed at their center
    BOOKING_CANCELLED,
    BOOKING_EXPIRED
}
