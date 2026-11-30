package com.its.backend.dto;

import com.its.backend.enums.PaymentStatus;
import com.its.backend.model.Payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record PaymentDto(UUID id, UUID bookingId, BigDecimal amount, String currency, String provider,
                         PaymentStatus status, String orderRef, String cardBrand, String cardLast4,
                         String failureReason, LocalDateTime paidAt, LocalDateTime createdAt) {

    public static PaymentDto from(Payment p) {
        return new PaymentDto(p.getId(), p.getBooking().getId(), p.getAmount(), p.getCurrency(), p.getProvider(),
                p.getStatus(), p.getOrderRef(), p.getCardBrand(), p.getCardLast4(), p.getFailureReason(),
                p.getPaidAt(), p.getCreatedAt());
    }
}
