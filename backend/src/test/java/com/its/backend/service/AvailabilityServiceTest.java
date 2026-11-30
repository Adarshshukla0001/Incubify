package com.its.backend.service;

import com.its.backend.dto.AvailabilityDto;
import com.its.backend.enums.BookingStatus;
import com.its.backend.enums.Role;
import com.its.backend.exception.BadRequestException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.enums.CenterStatus;
import com.its.backend.model.Booking;
import com.its.backend.model.Center;
import com.its.backend.repository.BookingRepository;
import com.its.backend.repository.CenterRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The date arithmetic behind "is the center free, and when is the next free start date?". */
class AvailabilityServiceTest {

    private BookingRepository bookingRepository;
    private CenterRepository centerRepository;
    private AvailabilityService service;
    private Center center;
    private final LocalDate base = LocalDate.now().plusDays(10);

    @BeforeEach
    void setUp() {
        bookingRepository = mock(BookingRepository.class);
        centerRepository = mock(CenterRepository.class);
        service = new AvailabilityService(bookingRepository, centerRepository);
        center = TestData.center(TestData.user(Role.PARTNER, "Pat Partner"), "1000");
        when(centerRepository.findById(center.getId())).thenReturn(Optional.of(center));
    }

    private Booking blocked(LocalDate start, LocalDate end) {
        return Booking.builder().center(center).startDate(start).endDate(end)
                .status(BookingStatus.CONFIRMED).build();
    }

    private void blockedPeriods(Booking... bookings) {
        when(bookingRepository.findBlocking(eq(center.getId()), any(), any())).thenReturn(List.of(bookings));
    }

    @Test
    void freeCenterIsAvailableOnRequestedDate() {
        blockedPeriods();
        AvailabilityDto result = service.getAvailability(center.getId(), base, 1);
        assertTrue(result.available());
        assertEquals(base, result.nextAvailableDate());
    }

    @Test
    void overlappingRequestIsNotAvailableAndNextFreeDateIsWhenTheBookingEnds() {
        LocalDate bookedEnd = base.plusDays(30);
        blockedPeriods(blocked(base, bookedEnd));

        AvailabilityDto result = service.getAvailability(center.getId(), base.plusDays(5), 1);

        assertFalse(result.available());
        assertEquals(bookedEnd, result.nextAvailableDate());
        assertEquals(1, result.blockedPeriods().size());
    }

    @Test
    void requestStartingExactlyWhenAnotherBookingEndsIsAvailable() {
        LocalDate bookedEnd = base.plusDays(30);
        blockedPeriods(blocked(base, bookedEnd));

        AvailabilityDto result = service.getAvailability(center.getId(), bookedEnd, 1);

        assertTrue(result.available());   // end date is the first free day: [start, end) half-open ranges
    }

    @Test
    void skipsOverSeveralBackToBackBookings() {
        blockedPeriods(blocked(base, base.plusDays(30)), blocked(base.plusDays(30), base.plusDays(60)));

        AvailabilityDto result = service.getAvailability(center.getId(), base, 1);

        assertFalse(result.available());
        assertEquals(base.plusDays(60), result.nextAvailableDate());
    }

    @Test
    void rejectsPastStartDateAndBadMonths() {
        assertThrows(BadRequestException.class,
                () -> service.getAvailability(center.getId(), LocalDate.now().minusDays(1), 1));
        assertThrows(BadRequestException.class, () -> service.getAvailability(center.getId(), base, 0));
        assertThrows(BadRequestException.class, () -> service.getAvailability(center.getId(), base, 25));
    }

    @Test
    void unapprovedCenterIsHidden() {
        center.setStatus(CenterStatus.PENDING);
        assertThrows(ResourceNotFoundException.class, () -> service.getAvailability(center.getId(), base, 1));
    }
}
