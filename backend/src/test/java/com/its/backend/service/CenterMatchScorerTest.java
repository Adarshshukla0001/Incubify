package com.its.backend.service;

import com.its.backend.dto.ComparisonDto;
import com.its.backend.enums.Role;
import com.its.backend.model.Amenity;
import com.its.backend.model.Center;
import com.its.backend.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CenterMatchScorerTest {

    private User owner;
    private Amenity wifi;
    private Amenity lab;
    private Amenity backup;

    @BeforeEach
    void setUp() {
        owner = TestData.user(Role.PARTNER, "Pat Partner");
        wifi = amenity("High-speed Wi-Fi");
        lab = amenity("Labs & Prototyping");
        backup = amenity("Power Backup");
    }

    private static Amenity amenity(String name) {
        Amenity a = Amenity.builder().name(name).build();
        a.setId(UUID.randomUUID());
        return a;
    }

    private Center center(String name, String price, int seats, double area, double rating, int reviews, Amenity... amenities) {
        Center c = TestData.center(owner, price);
        c.setName(name);
        c.setSeatingCapacity(seats);
        c.setAreaSquareFeet(area);
        c.setRating(rating);
        c.setTotalReviews(reviews);
        c.getAmenities().addAll(List.of(amenities));
        return c;
    }

    private static ComparisonDto.CenterVerdict of(ComparisonDto.Verdict v, Center c) {
        return v.ranking().stream().filter(r -> r.centerId().equals(c.getId())).findFirst().orElseThrow();
    }

    private static CenterMatchScorer.Requirement requirement(Integer people, String budget, Double area, Amenity... needed) {
        Map<UUID, String> names = new java.util.HashMap<>();
        Set<UUID> ids = new java.util.LinkedHashSet<>();
        for (Amenity a : needed) {
            ids.add(a.getId());
            names.put(a.getId(), a.getName());
        }
        return new CenterMatchScorer.Requirement(people, budget == null ? null : new BigDecimal(budget), area, ids, names);
    }

    @Test
    void aPerfectCenterScoresExactlyOneHundredPercent() {
        Center perfect = center("Perfect", "10000", 100, 5000, 5.0, 10, wifi, lab);

        ComparisonDto.Verdict v = CenterMatchScorer.score(
                List.of(new CenterMatchScorer.Candidate(perfect, 10.0)),
                requirement(20, "15000", 200.0, wifi, lab));

        assertEquals(100, of(v, perfect).scorePercent());
        assertEquals("Excellent match", of(v, perfect).label());
        assertEquals(perfect.getId(), v.bestCenterId());
    }

    @Test
    void weightsAddUpToOneHundred() {
        assertEquals(100, CenterMatchScorer.W_PRICE + CenterMatchScorer.W_SPACE + CenterMatchScorer.W_FACILITIES
                + CenterMatchScorer.W_LOCATION + CenterMatchScorer.W_RATING);
    }

    @Test
    void overBudgetLosesPointsButWithinBudgetKeepsThemAll() {
        Center cheap = center("Cheap", "12000", 100, 5000, 4.0, 5);
        Center dear = center("Dear", "18000", 100, 5000, 4.0, 5);

        ComparisonDto.Verdict v = CenterMatchScorer.score(
                List.of(new CenterMatchScorer.Candidate(cheap, 7.0), new CenterMatchScorer.Candidate(dear, 7.0)),
                requirement(10, "15000", null));

        double cheapPrice = of(v, cheap).criteria().stream().filter(c -> c.key().equals("price")).findFirst().orElseThrow().points();
        double dearPrice = of(v, dear).criteria().stream().filter(c -> c.key().equals("price")).findFirst().orElseThrow().points();
        assertEquals(20.0, cheapPrice, 0.05);
        assertEquals(16.0, dearPrice, 0.05);              // 20 % over budget -> 80 % of the points
        assertTrue(of(v, dear).gaps().stream().anyMatch(g -> g.contains("over your budget")));
        assertEquals(cheap.getId(), v.bestCenterId());
    }

    @Test
    void tooSmallForTheTeamIsReportedAsAGap() {
        Center small = center("Small", "10000", 8, 80, 4.0, 5);

        ComparisonDto.Verdict v = CenterMatchScorer.score(
                List.of(new CenterMatchScorer.Candidate(small, 7.0)), requirement(10, null, null));

        assertTrue(of(v, small).gaps().stream().anyMatch(g -> g.contains("Only 8 seats")));
        assertTrue(of(v, small).gaps().stream().anyMatch(g -> g.contains("sq ft short")));
    }

    @Test
    void missingRequiredFacilitiesAreNamedAndReduceTheScore() {
        Center half = center("Half", "10000", 100, 5000, 4.0, 5, wifi);

        ComparisonDto.Verdict v = CenterMatchScorer.score(
                List.of(new CenterMatchScorer.Candidate(half, 7.0)), requirement(10, null, null, wifi, lab));

        ComparisonDto.Criterion facilities = of(v, half).criteria().stream().filter(c -> c.key().equals("facilities")).findFirst().orElseThrow();
        assertEquals(10.0, facilities.points(), 0.05);     // 1 of 2 required = half of 20
        assertTrue(of(v, half).gaps().stream().anyMatch(g -> g.equals("Missing: Labs & Prototyping")));
    }

    @Test
    void unknownInformationGivesHalfPointsNotZero() {
        Center unknown = TestData.center(owner, "10000");       // no seats, area, reviews or facilities

        ComparisonDto.Verdict v = CenterMatchScorer.score(
                List.of(new CenterMatchScorer.Candidate(unknown, null)), CenterMatchScorer.Requirement.none());

        List<ComparisonDto.Criterion> criteria = of(v, unknown).criteria();
        assertEquals(10.0, criteria.stream().filter(c -> c.key().equals("space")).findFirst().orElseThrow().points(), 0.05);
        assertEquals(12.5, criteria.stream().filter(c -> c.key().equals("location")).findFirst().orElseThrow().points(), 0.05);
        assertEquals(7.5, criteria.stream().filter(c -> c.key().equals("rating")).findFirst().orElseThrow().points(), 0.05);
    }

    @Test
    void withoutARequirementTheCentersAreComparedWithEachOther() {
        Center cheap = center("Cheap", "10000", 50, 3000, 4.0, 5);
        Center dear = center("Dear", "20000", 50, 3000, 4.0, 5);

        ComparisonDto.Verdict v = CenterMatchScorer.score(
                List.of(new CenterMatchScorer.Candidate(cheap, 6.0), new CenterMatchScorer.Candidate(dear, 6.0)),
                CenterMatchScorer.Requirement.none());

        assertEquals(false, v.requirementBased());
        assertEquals(cheap.getId(), v.bestCenterId());
        assertTrue(v.summary().contains("best overall choice"));
        assertEquals(2, v.ranking().size());
        assertTrue(v.ranking().get(0).scorePercent() >= v.ranking().get(1).scorePercent());
    }

    @Test
    void summaryNamesTheWinnerAndItsPercentage() {
        Center a = center("Alpha Hub", "10000", 100, 5000, 4.5, 5, wifi);

        ComparisonDto.Verdict v = CenterMatchScorer.score(
                List.of(new CenterMatchScorer.Candidate(a, 8.0)), requirement(10, "15000", null, wifi));

        assertTrue(v.requirementBased());
        assertTrue(v.summary().startsWith("Alpha Hub is the closest match to your requirement ("));
        assertTrue(v.summary().contains(of(v, a).scorePercent() + "%"));
    }

    @Test
    void labelsFollowThePercentage() {
        assertEquals("Excellent match", CenterMatchScorer.label(85));
        assertEquals("Good match", CenterMatchScorer.label(70));
        assertEquals("Fair match", CenterMatchScorer.label(50));
        assertEquals("Weak match", CenterMatchScorer.label(49));
    }
}
