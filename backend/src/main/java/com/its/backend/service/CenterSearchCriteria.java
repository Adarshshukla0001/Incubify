package com.its.backend.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Everything a client can filter on. A null field means "do not filter by this".
 * startDate + months: only centers that are free for the WHOLE stay (uses the Phase 2 booking dates).
 */
public record CenterSearchCriteria(
        String q, String location,
        BigDecimal minPrice, BigDecimal maxPrice,
        Integer minCapacity, Integer maxCapacity,
        Double minRating,
        Boolean wifi, Boolean meetingRooms, Boolean labs,
        List<UUID> amenityIds,
        Boolean availableOnly,
        LocalDate startDate, Integer months) {
}
