package com.its.backend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * DTO for recommendation request.
 */
@Data
public class RecommendationRequestDto {
    @NotNull(message = "User ID cannot be null")
    private Long userId;

    private String category;

    @Min(value = 1, message = "Limit must be at least 1")
    private int limit = 10;

    private String algorithmType; // e.g., "collaborative", "content-based"
}
