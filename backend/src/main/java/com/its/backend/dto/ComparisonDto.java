package com.its.backend.dto;

import com.its.backend.enums.PlaceCategory;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Side-by-side comparison of 2-4 centers plus a final "best for you" verdict.
 * best maps a criterion (lowestPrice, highestRating, largestArea, largestCapacity, bestLocality)
 * to the id of the center that wins it, so the UI can highlight it.
 */
public record ComparisonDto(List<Entry> centers, Map<String, UUID> best, Verdict verdict) {

    public record Entry(CenterDto center, Double pricePerSeat,
                        Double connectivityScore, Double infrastructureScore, Double overallScore,
                        Map<PlaceCategory, LocalityDto.PlaceDto> nearest) {
    }

    /** One line of the score sheet: weight = the maximum points, points = what this center earned. */
    public record Criterion(String key, String label, int weight, double points, String note) {
    }

    public record CenterVerdict(UUID centerId, String centerName, int scorePercent, String label,
                                List<Criterion> criteria, List<String> strengths, List<String> gaps) {
    }

    /**
     * requirementBased = true when the client's own requirement (team size, budget, facilities...) was used;
     * otherwise the centers are only compared with each other.
     */
    public record Verdict(UUID bestCenterId, String summary, boolean requirementBased, List<CenterVerdict> ranking) {
    }
}
