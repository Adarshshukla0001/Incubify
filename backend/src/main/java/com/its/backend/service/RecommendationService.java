package com.its.backend.service;

import com.its.backend.dto.RecommendationRequestDto;
import com.its.backend.dto.RecommendationResponseDto;
import java.util.List;

public interface RecommendationService {
    List<RecommendationResponseDto> getRecommendations(RecommendationRequestDto request);
}
