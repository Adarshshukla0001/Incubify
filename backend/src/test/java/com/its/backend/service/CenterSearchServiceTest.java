package com.its.backend.service;

import com.its.backend.exception.BadRequestException;
import com.its.backend.repository.CenterRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class CenterSearchServiceTest {

    private final CenterSearchService service = new CenterSearchService(mock(CenterRepository.class));

    private static CenterSearchCriteria criteria(BigDecimal min, BigDecimal max, Integer minCap, Integer maxCap,
                                                 Double rating, LocalDate start, Integer months, List<UUID> amenities) {
        return new CenterSearchCriteria(null, null, min, max, minCap, maxCap, rating, null, null, null,
                amenities, null, start, months);
    }

    private static CenterSearchCriteria empty() {
        return criteria(null, null, null, null, null, null, null, null);
    }

    @Test
    void sortKeysAreWhitelisted() {
        Sort price = CenterSearchService.toSort("price_asc");
        assertTrue(price.getOrderFor("monthlyPrice").isAscending());
        assertEquals(Sort.NullHandling.NULLS_LAST, price.getOrderFor("monthlyPrice").getNullHandling());

        assertTrue(CenterSearchService.toSort("price_desc").getOrderFor("monthlyPrice").isDescending());
        assertTrue(CenterSearchService.toSort("rating").getOrderFor("rating").isDescending());
        assertTrue(CenterSearchService.toSort(null).getOrderFor("rating").isDescending());   // default
        assertThrows(BadRequestException.class, () -> CenterSearchService.toSort("password; drop table users"));
    }

    @Test
    void everySortEndsWithAStableTieBreaker() {
        for (String key : List.of("relevance", "price_asc", "price_desc", "rating", "capacity", "newest")) {
            assertTrue(CenterSearchService.toSort(key).getOrderFor("id") != null, key);
        }
    }

    @Test
    void likeWildcardsInUserTextAreEscaped() {
        assertEquals("%pune%", CenterSpecifications.likePattern("  Pune "));
        assertEquals("%50\\%\\_off\\\\%", CenterSpecifications.likePattern("50%_off\\"));
    }

    @Test
    void rejectsBadPagingAndRanges() {
        assertThrows(BadRequestException.class, () -> service.search(empty(), "relevance", -1, 12));
        assertThrows(BadRequestException.class, () -> service.search(empty(), "relevance", 0, 0));
        assertThrows(BadRequestException.class, () -> service.search(empty(), "relevance", 0, 51));
        assertThrows(BadRequestException.class, () -> service.search(
                criteria(new BigDecimal("20000"), new BigDecimal("5000"), null, null, null, null, null, null), "relevance", 0, 12));
        assertThrows(BadRequestException.class, () -> service.search(
                criteria(null, null, 50, 10, null, null, null, null), "relevance", 0, 12));
        assertThrows(BadRequestException.class, () -> service.search(
                criteria(null, null, null, null, 7.0, null, null, null), "relevance", 0, 12));
    }

    @Test
    void rejectsPastStartDatesAndAbsurdDurations() {
        assertThrows(BadRequestException.class, () -> service.search(
                criteria(null, null, null, null, null, LocalDate.now().minusDays(1), 3, null), "relevance", 0, 12));
        assertThrows(BadRequestException.class, () -> service.search(
                criteria(null, null, null, null, null, LocalDate.now().plusDays(1), 99, null), "relevance", 0, 12));
    }
}
