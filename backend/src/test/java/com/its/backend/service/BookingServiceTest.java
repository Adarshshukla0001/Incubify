package com.its.backend.service;

import com.its.backend.dto.BookingDto;
import com.its.backend.enums.BookingPaymentStatus;
import com.its.backend.enums.BookingStatus;
import com.its.backend.enums.DurationPlan;
import com.its.backend.enums.RequestStatus;
import com.its.backend.enums.Role;
import com.its.backend.exception.ConflictException;
import com.its.backend.exception.ForbiddenException;
import com.its.backend.model.Booking;
import com.its.backend.model.Center;
import com.its.backend.model.CenterRequest;
import com.its.backend.model.User;
import com.its.backend.repository.BookingRepository;
import com.its.backend.repository.CenterRepository;
import com.its.backend.repository.CenterRequestRepository;
import com.its.backend.security.AuthUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Business rules of BookingService: overlap rejection, reservation hold, confirmation re-check. */
class BookingServiceTest {

    private BookingRepository bookingRepository;
    private CenterRequestRepository requestRepository;
    private CenterRepository centerRepository;
    private AvailabilityService availabilityService;
    private NotificationService notificationService;
    private BookingService service;

    private User client;
    private User owner;
    private Center center;
    private AuthUser me;

    @BeforeEach
    void setUp() {
        bookingRepository = mock(BookingRepository.class);
        requestRepository = mock(CenterRequestRepository.class);
        centerRepository = mock(CenterRepository.class);
        availabilityService = mock(AvailabilityService.class);
        notificationService = mock(NotificationService.class);
        service = new BookingService(bookingRepository, requestRepository, centerRepository,
                availabilityService, notificationService, 15);

        client = TestData.user(Role.CLIENT, "Asha Client");
        owner = TestData.user(Role.PARTNER, "Pat Partner");
        center = TestData.center(owner, "1000");
        me = new AuthUser(client.getId(), client.getEmail(), Role.CLIENT);

        when(centerRepository.findByIdForUpdate(center.getId())).thenReturn(Optional.of(center));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private CenterRequest approvedRequest() {
        CenterRequest r = CenterRequest.builder().center(center).client(client).status(RequestStatus.APPROVED)
                .duration(DurationPlan.QUARTERLY).seatsRequired(3)
                .preferredJoiningDate(LocalDate.now().plusDays(5)).build();
        r.setId(UUID.randomUUID());
        when(requestRepository.findById(r.getId())).thenReturn(Optional.of(r));
        return r;
    }

    private Booking pendingBooking() {
        Booking b = Booking.builder().center(center).client(client).plan(DurationPlan.MONTHLY)
                .startDate(LocalDate.now().plusDays(5)).endDate(LocalDate.now().plusDays(35))
                .durationDays(30).seats(1).totalPrice(new BigDecimal("1000.00"))
                .status(BookingStatus.PENDING).paymentStatus(BookingPaymentStatus.UNPAID)
                .holdExpiresAt(LocalDateTime.now().plusMinutes(10)).build();
        b.setId(UUID.randomUUID());
        return b;
    }

    // ---------- creating a reservation ----------

    @Test
    void rejectsBookingWhenDatesOverlapAnotherBooking() {
        CenterRequest request = approvedRequest();
        when(availabilityService.isFree(eq(center.getId()), any(LocalDate.class), any(LocalDate.class), isNull()))
                .thenReturn(false);

        ConflictException ex = assertThrows(ConflictException.class,
                () -> service.createBookingFromRequest(request.getId(), me));

        assertTrue(ex.getMessage().contains("no longer available"));
        verify(bookingRepository, never()).save(any(Booking.class));
        assertEquals(RequestStatus.APPROVED, request.getStatus());   // request untouched, client can try other dates
    }

    @Test
    void createsPendingHoldWithCorrectPriceWhenDatesAreFree() {
        CenterRequest request = approvedRequest();
        when(availabilityService.isFree(eq(center.getId()), any(LocalDate.class), any(LocalDate.class), isNull()))
                .thenReturn(true);

        BookingDto dto = service.createBookingFromRequest(request.getId(), me);

        assertEquals(BookingStatus.PENDING, dto.status());
        assertEquals(BookingPaymentStatus.UNPAID, dto.paymentStatus());
        assertEquals(0, new BigDecimal("3000.00").compareTo(dto.totalPrice()));   // 1000 x 3 months
        assertNotNull(dto.holdExpiresAt());
        assertTrue(dto.holdExpiresAt().isAfter(LocalDateTime.now()));
        assertEquals(request.getPreferredJoiningDate(), dto.startDate());
        assertEquals(request.getPreferredJoiningDate().plusMonths(3), dto.endDate());
        assertEquals(RequestStatus.CONVERTED, request.getStatus());
    }

    @Test
    void cannotBookSomeoneElsesRequest() {
        CenterRequest request = approvedRequest();
        AuthUser stranger = new AuthUser(UUID.randomUUID(), "x@example.com", Role.CLIENT);

        assertThrows(ForbiddenException.class, () -> service.createBookingFromRequest(request.getId(), stranger));
    }

    @Test
    void requestThatIsNotApprovedCannotBeBooked() {
        CenterRequest request = approvedRequest();
        request.setStatus(RequestStatus.PENDING);

        assertThrows(ConflictException.class, () -> service.createBookingFromRequest(request.getId(), me));
    }

    @Test
    void refusesToBookCenterWithoutPrice() {
        center.setMonthlyPrice(null);
        CenterRequest request = approvedRequest();
        when(availabilityService.isFree(any(), any(), any(), any())).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.createBookingFromRequest(request.getId(), me));
    }

    // ---------- confirming after payment (re-verification) ----------

    @Test
    void confirmsAndMarksPaidWhenDatesStillFree() {
        Booking booking = pendingBooking();
        when(availabilityService.isFree(center.getId(), booking.getStartDate(), booking.getEndDate(), booking.getId()))
                .thenReturn(true);

        assertTrue(service.confirmAfterPayment(booking));

        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertEquals(BookingPaymentStatus.PAID, booking.getPaymentStatus());
        assertEquals(null, booking.getHoldExpiresAt());
        verify(availabilityService).refreshCenterAvailability(center);
    }

    @Test
    void doesNotConfirmWhenAnotherBookingTookTheDatesMeanwhile() {
        Booking booking = pendingBooking();
        when(availabilityService.isFree(center.getId(), booking.getStartDate(), booking.getEndDate(), booking.getId()))
                .thenReturn(false);

        assertFalse(service.confirmAfterPayment(booking));

        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertEquals(BookingPaymentStatus.UNPAID, booking.getPaymentStatus());
    }

    @Test
    void expiredHoldCanStillBeConfirmedIfDatesAreFree() {
        Booking booking = pendingBooking();
        booking.setStatus(BookingStatus.EXPIRED);
        when(availabilityService.isFree(center.getId(), booking.getStartDate(), booking.getEndDate(), booking.getId()))
                .thenReturn(true);

        assertTrue(service.confirmAfterPayment(booking));
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
    }

    // ---------- cancelling ----------

    @Test
    void clientCanCancelOwnUnpaidReservationButNotSomeoneElses() {
        Booking booking = pendingBooking();
        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        assertThrows(ForbiddenException.class, () -> service.cancelMyPendingBooking(booking.getId(),
                new AuthUser(UUID.randomUUID(), "x@example.com", Role.CLIENT)));

        BookingDto dto = service.cancelMyPendingBooking(booking.getId(), me);
        assertEquals(BookingStatus.CANCELLED, dto.status());
    }

    @Test
    void confirmedBookingCannotBeCancelledByClient() {
        Booking booking = pendingBooking();
        booking.setStatus(BookingStatus.CONFIRMED);
        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        assertThrows(ConflictException.class, () -> service.cancelMyPendingBooking(booking.getId(), me));
    }
}
