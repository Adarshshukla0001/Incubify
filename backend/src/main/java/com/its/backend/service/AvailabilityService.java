package com.its.backend.service;

import com.its.backend.dto.AvailabilityDto;
import com.its.backend.enums.AvailabilityStatus;
import com.its.backend.enums.BookingStatus;
import com.its.backend.enums.CenterStatus;
import com.its.backend.exception.BadRequestException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.model.Booking;
import com.its.backend.model.Center;
import com.its.backend.repository.BookingRepository;
import com.its.backend.repository.CenterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * The single place that answers "is this center free on these dates?".
 * Rule: a center is booked as a whole; two bookings for the same center must never overlap.
 * Dates are half-open [start, end): the end date is the first day the center is free again.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AvailabilityService {

    /** "Exclude nothing" marker (a null UUID parameter cannot be used safely in the JPQL query). */
    public static final UUID NO_BOOKING = new UUID(0L, 0L);

    private final BookingRepository bookingRepository;
    private final CenterRepository centerRepository;

    public boolean isFree(UUID centerId, LocalDate start, LocalDate end, UUID excludeBookingId) {
        UUID exclude = excludeBookingId == null ? NO_BOOKING : excludeBookingId;
        return !bookingRepository.existsOverlap(centerId, start, end, LocalDateTime.now(), exclude);
    }

    /** Public information for the booking screen: blocked date ranges and the next free start date. */
    public AvailabilityDto getAvailability(UUID centerId, LocalDate startDate, int months) {
        Center center = centerRepository.findById(centerId)
                .orElseThrow(() -> new ResourceNotFoundException("Center not found"));
        if (center.getStatus() != CenterStatus.APPROVED) {
            throw new ResourceNotFoundException("Center not found");
        }
        if (months < 1 || months > 24) {
            throw new BadRequestException("months must be between 1 and 24");
        }
        LocalDate start = startDate == null ? LocalDate.now() : startDate;
        if (start.isBefore(LocalDate.now())) {
            throw new BadRequestException("Start date cannot be in the past");
        }
        LocalDate end = start.plusMonths(months);

        List<Booking> blocking = bookingRepository.findBlocking(centerId, start, LocalDateTime.now());

        // Slide the start date forward past every booking that is in the way
        long lengthDays = ChronoUnit.DAYS.between(start, end);
        LocalDate candidate = start;
        boolean moved = true;
        while (moved) {
            moved = false;
            LocalDate candidateEnd = candidate.plusDays(lengthDays);
            for (Booking b : blocking) {
                if (b.getStartDate().isBefore(candidateEnd) && b.getEndDate().isAfter(candidate)) {
                    candidate = b.getEndDate();
                    moved = true;
                    break;
                }
            }
        }

        List<AvailabilityDto.BlockedPeriod> periods = blocking.stream()
                .map(b -> new AvailabilityDto.BlockedPeriod(b.getStartDate(), b.getEndDate())).toList();
        return new AvailabilityDto(centerId, start, end, candidate.equals(start), candidate, periods);
    }

    /**
     * Keeps the center's AVAILABLE/OCCUPIED flag (used by the public list) in line with its bookings:
     * OCCUPIED while a confirmed booking is running today. Call inside a write transaction.
     */
    @Transactional
    public void refreshCenterAvailability(Center center) {
        LocalDate today = LocalDate.now();
        boolean occupied = bookingRepository
                .existsByCenter_IdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThan(
                        center.getId(), BookingStatus.CONFIRMED, today, today);
        center.setAvailabilityStatus(occupied ? AvailabilityStatus.OCCUPIED : AvailabilityStatus.AVAILABLE);
        centerRepository.save(center);
    }
}
