package com.its.backend.service;

import com.its.backend.enums.PlaceCategory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

/**
 * Turns "nearest place of each kind" into easy 0-10 scores. Every rule is a plain, explainable formula:
 * a place scores 1.0 when it is closer than its "good" distance, 0.0 when it is farther than its "max"
 * distance, and falls off in a straight line in between. A kind that was not found scores 0.
 */
public final class LocalityScoring {

    private LocalityScoring() {
    }

    public record Scores(double connectivity, double infrastructure, double overall) {
    }

    /** One scoring rule: category, weight in its group, good distance (m), maximum distance (m). */
    private record Rule(PlaceCategory category, double weight, int good, int max) {
    }

    // Connectivity = how easily people, clients and visitors can reach the center
    private static final List<Rule> CONNECTIVITY = List.of(
            new Rule(PlaceCategory.BUS_STOP, 0.30, 400, 2000),
            new Rule(PlaceCategory.METRO, 0.25, 1000, 8000),
            new Rule(PlaceCategory.RAILWAY_STATION, 0.25, 2000, 15000),
            new Rule(PlaceCategory.AIRPORT, 0.20, 20000, 80000));

    // Facilities = everyday services around the center (weights add up to 1.0)
    private static final List<Rule> INFRASTRUCTURE = List.of(
            new Rule(PlaceCategory.HOSPITAL, 0.22, 1500, 6000),
            new Rule(PlaceCategory.BANK, 0.12, 600, 3000),
            new Rule(PlaceCategory.ATM, 0.12, 400, 2000),
            new Rule(PlaceCategory.BUSINESS_CENTER, 0.18, 1000, 8000),
            new Rule(PlaceCategory.POLICE_STATION, 0.10, 1500, 6000),
            new Rule(PlaceCategory.HOTEL, 0.10, 1000, 5000),
            new Rule(PlaceCategory.CAFE, 0.08, 400, 1500),
            new Rule(PlaceCategory.PARKING, 0.08, 200, 1000));

    /** @param nearestMeters nearest distance per category (a category that was not found is simply absent) */
    public static Scores score(Map<PlaceCategory, Integer> nearestMeters) {
        double connectivity = groupScore(CONNECTIVITY, nearestMeters);
        double infrastructure = groupScore(INFRASTRUCTURE, nearestMeters);
        return new Scores(connectivity, infrastructure, round1((connectivity + infrastructure) / 2));
    }

    /** 1.0 inside 'good', 0.0 beyond 'max', linear in between. */
    static double proximity(int meters, int good, int max) {
        if (meters <= good) {
            return 1.0;
        }
        if (meters >= max) {
            return 0.0;
        }
        return 1.0 - (double) (meters - good) / (max - good);
    }

    private static double groupScore(List<Rule> rules, Map<PlaceCategory, Integer> nearest) {
        double sum = 0;
        for (Rule r : rules) {
            Integer meters = nearest.get(r.category());
            sum += r.weight() * (meters == null ? 0.0 : proximity(meters, r.good(), r.max()));
        }
        return round1(sum * 10);
    }

    private static double round1(double v) {
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }
}
