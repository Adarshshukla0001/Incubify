package com.its.backend.dto;

import com.its.backend.enums.BookingPaymentStatus;
import com.its.backend.enums.BookingStatus;
import com.its.backend.enums.DurationPlan;
import com.its.backend.model.Booking;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record BookingDto(
        UUID id, UUID centerId, String centerName,
        UUID clientId, String clientName, String clientEmail, String clientPhone,
        DurationPlan duration, LocalDate startDate, LocalDate endDate, int durationDays, int seats,
        BigDecimal totalPrice, BookingStatus status, BookingPaymentStatus paymentStatus,
        LocalDateTime holdExpiresAt, LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static BookingDto from(Booking b) {
        return new BookingDto(
                b.getId(), b.getCenter().getId(), b.getCenter().getName(),
                b.getClient().getId(), b.getClient().getName(), b.getClient().getEmail(), b.getClient().getPhone(),
                b.getPlan(), b.getStartDate(), b.getEndDate(), b.getDurationDays(), b.getSeats(),
                b.getTotalPrice(), b.getStatus(), b.getPaymentStatus(),
                b.getHoldExpiresAt(), b.getCreatedAt(), b.getUpdatedAt());
    }
}
