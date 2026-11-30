package com.its.backend.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateReviewRequest(
        @NotNull(message = "centerId is required") UUID centerId,
        @NotNull(message = "Rating is required")
        @DecimalMin(value = "1.0", message = "Rating must be between 1 and 5")
        @DecimalMax(value = "5.0", message = "Rating must be between 1 and 5") Double rating,
        @Size(max = 2000, message = "Comment must be at most 2000 characters") String comment) {
}
