package com.its.backend.dto;

import com.its.backend.enums.DurationPlan;
import com.its.backend.enums.RequestStatus;
import com.its.backend.model.CenterRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Flat shape (centerId, centerName, clientEmail...) kept identical to what the frontend already reads. */
public record CenterRequestDto(
        UUID id, UUID centerId, String centerName, String centerImage,
        UUID clientId, String clientName, String clientEmail,
        String note, RequestStatus status,
        String startupName, String industry, String startupDescription,
        Integer teamSize, Integer seatsRequired, DurationPlan duration,
        LocalDate preferredJoiningDate, String additionalRequirements,
        LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static CenterRequestDto from(CenterRequest r) {
        return new CenterRequestDto(
                r.getId(), r.getCenter().getId(), r.getCenter().getName(), r.getCenter().getMainImage(),
                r.getClient().getId(), r.getClient().getName(), r.getClient().getEmail(),
                r.getNote(), r.getStatus(),
                r.getStartupName(), r.getIndustry(), r.getStartupDescription(),
                r.getTeamSize(), r.getSeatsRequired(), r.getDuration(),
                r.getPreferredJoiningDate(), r.getAdditionalRequirements(),
                r.getCreatedAt(), r.getUpdatedAt());
    }
}
