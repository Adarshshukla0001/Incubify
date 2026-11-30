package com.its.backend.service;

import com.its.backend.enums.PlaceCategory;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalityScoringTest {

    @Test
    void proximityIsOneWhenClose_zeroWhenFar_andLinearBetween() {
        assertEquals(1.0, LocalityScoring.proximity(100, 400, 1500), 0.0001);
        assertEquals(1.0, LocalityScoring.proximity(400, 400, 1500), 0.0001);
        assertEquals(0.5, LocalityScoring.proximity(950, 400, 1500), 0.0001);
        assertEquals(0.0, LocalityScoring.proximity(1500, 400, 1500), 0.0001);
        assertEquals(0.0, LocalityScoring.proximity(9000, 400, 1500), 0.0001);
    }

    @Test
    void nothingFoundGivesZero() {
        LocalityScoring.Scores s = LocalityScoring.score(Map.of());
        assertEquals(0.0, s.connectivity(), 0.05);
        assertEquals(0.0, s.infrastructure(), 0.05);
        assertEquals(0.0, s.overall(), 0.05);
    }

    @Test
    void everythingVeryCloseGivesTen() {
        Map<PlaceCategory, Integer> all = new EnumMap<>(PlaceCategory.class);
        for (PlaceCategory c : PlaceCategory.values()) {
            all.put(c, 10);
        }
        LocalityScoring.Scores s = LocalityScoring.score(all);
        assertEquals(10.0, s.connectivity(), 0.05);
        assertEquals(10.0, s.infrastructure(), 0.05);
        assertEquals(10.0, s.overall(), 0.05);
    }

    @Test
    void aPerfectBusStopAloneScoresItsWeightOfConnectivity() {
        // bus stop weight is 0.30 -> 3.0 of 10 connectivity, nothing for infrastructure
        LocalityScoring.Scores s = LocalityScoring.score(Map.of(PlaceCategory.BUS_STOP, 100));
        assertEquals(3.0, s.connectivity(), 0.05);
        assertEquals(0.0, s.infrastructure(), 0.05);
        assertEquals(1.5, s.overall(), 0.05);
    }

    @Test
    void aFarAirportStillCountsABit() {
        // good distance 20 km, max 80 km: an airport 50 km away is halfway = 0.5 x weight 0.20 x 10 = 1.0
        LocalityScoring.Scores s = LocalityScoring.score(Map.of(PlaceCategory.AIRPORT, 50_000));
        assertEquals(1.0, s.connectivity(), 0.05);
    }

    @Test
    void banksAndAtmsCountSeparately() {
        double bankOnly = LocalityScoring.score(Map.of(PlaceCategory.BANK, 100)).infrastructure();
        double both = LocalityScoring.score(Map.of(PlaceCategory.BANK, 100, PlaceCategory.ATM, 100)).infrastructure();
        assertEquals(1.2, bankOnly, 0.05);
        assertEquals(2.4, both, 0.05);
    }

    @Test
    void closerPlacesNeverScoreLowerThanFartherOnes() {
        double near = LocalityScoring.score(Map.of(PlaceCategory.HOSPITAL, 500)).infrastructure();
        double mid = LocalityScoring.score(Map.of(PlaceCategory.HOSPITAL, 3000)).infrastructure();
        double far = LocalityScoring.score(Map.of(PlaceCategory.HOSPITAL, 5900)).infrastructure();
        assertTrue(near >= mid && mid >= far);
    }
}
