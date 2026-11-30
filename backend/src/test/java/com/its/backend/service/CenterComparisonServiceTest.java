package com.its.backend.service;

import com.its.backend.dto.ComparisonDto;
import com.its.backend.enums.CenterStatus;
import com.its.backend.enums.Role;
import com.its.backend.exception.BadRequestException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.model.Center;
import com.its.backend.model.LocalityIntelligence;
import com.its.backend.model.User;
import com.its.backend.repository.AmenityRepository;
import com.its.backend.repository.CenterRepository;
import com.its.backend.repository.LocalityIntelligenceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CenterComparisonServiceTest {

    private CenterRepository centerRepository;
    private LocalityIntelligenceRepository localityRepository;
    private CenterComparisonService service;
    private Center a;
    private Center b;

    @BeforeEach
    void setUp() {
        centerRepository = mock(CenterRepository.class);
        localityRepository = mock(LocalityIntelligenceRepository.class);
        service = new CenterComparisonService(centerRepository, localityRepository, mock(AmenityRepository.class));

        User owner = TestData.user(Role.PARTNER, "Pat Partner");
        a = TestData.center(owner, "18000");
        a.setName("Alpha Hub");
        a.setSeatingCapacity(120);
        a.setAreaSquareFeet(6000.0);
        a.setRating(4.0);
        a.setTotalReviews(3);

        b = TestData.center(owner, "12000");
        b.setName("Beta Hub");
        b.setSeatingCapacity(150);
        b.setAreaSquareFeet(5000.0);
        b.setRating(0.0);
        b.setTotalReviews(0);

        when(localityRepository.findByCenter_IdIn(any())).thenReturn(List.of());
    }

    @Test
    void needsBetweenTwoAndFourDistinctCenters() {
        assertThrows(BadRequestException.class, () -> service.compare(List.of(a.getId())));
        assertThrows(BadRequestException.class, () -> service.compare(List.of(a.getId(), a.getId())));   // same twice = one
        assertThrows(BadRequestException.class, () -> service.compare(List.of(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID())));
        assertThrows(BadRequestException.class, () -> service.compare(null));
    }

    @Test
    void unknownOrUnapprovedCentersAreNotFound() {
        when(centerRepository.findAllById(any())).thenReturn(List.of(a));
        assertThrows(ResourceNotFoundException.class, () -> service.compare(List.of(a.getId(), b.getId())));

        b.setStatus(CenterStatus.PENDING);
        when(centerRepository.findAllById(any())).thenReturn(List.of(a, b));
        assertThrows(ResourceNotFoundException.class, () -> service.compare(List.of(a.getId(), b.getId())));
    }

    @Test
    void keepsTheUsersOrderAndPicksTheWinnerOfEachCriterion() {
        when(centerRepository.findAllById(any())).thenReturn(List.of(b, a));        // database order differs
        LocalityIntelligence alphaLocality = LocalityIntelligence.builder().center(a)
                .connectivityScore(8.0).infrastructureScore(7.0).overallScore(7.5).build();
        when(localityRepository.findByCenter_IdIn(any())).thenReturn(List.of(alphaLocality));

        ComparisonDto result = service.compare(List.of(a.getId(), b.getId()));

        assertEquals(a.getId(), result.centers().get(0).center().id());
        assertEquals(b.getId(), result.centers().get(1).center().id());
        assertEquals(b.getId(), result.best().get("lowestPrice"));
        assertEquals(a.getId(), result.best().get("largestArea"));
        assertEquals(b.getId(), result.best().get("largestCapacity"));
        assertEquals(a.getId(), result.best().get("highestRating"));       // Beta has no reviews, so it cannot win
        assertEquals(a.getId(), result.best().get("bestLocality"));
        assertEquals(7.5, result.centers().get(0).overallScore());
        assertNull(result.centers().get(1).overallScore());
    }

    @Test
    void pricePerSeatIsMonthlyPriceDividedByCapacity() {
        assertEquals(150.0, CenterComparisonService.pricePerSeat(a));        // 18000 / 120
        a.setSeatingCapacity(null);
        assertNull(CenterComparisonService.pricePerSeat(a));
        a.setSeatingCapacity(0);
        assertNull(CenterComparisonService.pricePerSeat(a));
    }

    @Test
    void criterionWithNoDataHasNoWinner() {
        b.setAreaSquareFeet(null);
        a.setAreaSquareFeet(null);
        when(centerRepository.findAllById(any())).thenReturn(List.of(a, b));

        ComparisonDto result = service.compare(List.of(a.getId(), b.getId()));

        assertNull(result.best().get("largestArea"));
        assertNull(result.best().get("bestLocality"));
    }

    @Test
    void verdictIsIncludedAndNamesAWinner() {
        when(centerRepository.findAllById(any())).thenReturn(List.of(a, b));

        ComparisonDto result = service.compare(List.of(a.getId(), b.getId()));

        assertEquals(2, result.verdict().ranking().size());
        assertEquals(result.verdict().ranking().get(0).centerId(), result.verdict().bestCenterId());
        assertEquals(false, result.verdict().requirementBased());     // no requirement was sent
    }

    @Test
    void verdictUsesTheRequirementWhenGiven() {
        when(centerRepository.findAllById(any())).thenReturn(List.of(a, b));

        ComparisonDto result = service.compare(List.of(a.getId(), b.getId()), 10, new java.math.BigDecimal("14000"), null, null);

        assertEquals(true, result.verdict().requirementBased());
        assertEquals(b.getId(), result.verdict().bestCenterId());      // Beta (12000) fits the 14000 budget, Alpha (18000) does not
    }

    @Test
    void rejectsAnImpossibleTeamSizeOrNegativeBudget() {
        assertThrows(BadRequestException.class, () -> service.compare(List.of(a.getId(), b.getId()), 0, null, null, null));
        assertThrows(BadRequestException.class, () -> service.compare(List.of(a.getId(), b.getId()), null,
                new java.math.BigDecimal("-1"), null, null));
    }
}
