package com.its.backend.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Answer to "is this center free for [startDate, endDate)?".
 * blockedPeriods lists the already-reserved date ranges; nextAvailableDate is the first start date
 * (on or after the requested one) from which the same length of stay would be free.
 */
public record AvailabilityDto(UUID centerId, LocalDate startDate, LocalDate endDate, boolean available,
                              LocalDate nextAvailableDate, List<BlockedPeriod> blockedPeriods) {

    public record BlockedPeriod(LocalDate startDate, LocalDate endDate) {
    }
}
