package com.its.backend.dto;

import com.its.backend.model.Review;

import java.time.LocalDateTime;
import java.util.UUID;

public record ReviewDto(UUID id, UUID centerId, String centerName,
                        UUID clientId, String clientName, String clientAvatar,
                        double rating, String comment, LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static ReviewDto from(Review r) {
        return new ReviewDto(r.getId(), r.getCenter().getId(), r.getCenter().getName(),
                r.getClient().getId(), r.getClient().getName(), r.getClient().getProfilePicture(),
                r.getRating(), r.getComment(), r.getCreatedAt(), r.getUpdatedAt());
    }
}
