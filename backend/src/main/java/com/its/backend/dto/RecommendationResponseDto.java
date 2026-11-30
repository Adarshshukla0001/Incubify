package com.its.backend.dto;

import lombok.Data;

/**
 * DTO for recommendation response.
 */
@Data
public class RecommendationResponseDto {
    private Long recommendationId;
    private String recommendationText;
    private double score;
}
