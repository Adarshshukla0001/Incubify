package com.its.backend.dto;

import com.its.backend.model.Agreement;

import java.time.LocalDateTime;
import java.util.UUID;

public record AgreementDto(UUID id, UUID bookingId, String agreementNumber, String centerName,
                           String clientName, LocalDateTime clientAcceptedAt, String termsText,
                           LocalDateTime createdAt) {

    public static AgreementDto from(Agreement a) {
        return new AgreementDto(a.getId(), a.getBooking().getId(), a.getAgreementNumber(),
                a.getBooking().getCenter().getName(), a.getBooking().getClient().getName(),
                a.getClientAcceptedAt(), a.getTermsText(), a.getCreatedAt());
    }
}
