package com.its.backend.service;

import com.its.backend.dto.BookingDto;
import com.its.backend.enums.BookingPaymentStatus;
import com.its.backend.enums.BookingStatus;
import com.its.backend.enums.CenterStatus;
import com.its.backend.enums.DurationPlan;
import com.its.backend.enums.NotificationType;
import com.its.backend.enums.RequestStatus;
import com.its.backend.exception.BadRequestException;
import com.its.backend.exception.ConflictException;
import com.its.backend.exception.ForbiddenException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.model.Booking;
import com.its.backend.model.Center;
import com.its.backend.model.CenterRequest;
import com.its.backend.repository.BookingRepository;
import com.its.backend.repository.CenterRepository;
import com.its.backend.repository.CenterRequestRepository;
import com.its.backend.security.AuthUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Booking life cycle:
 *   approved request --(create)--> PENDING booking that HOLDS its dates for a few minutes
 *   --(payment verified)--> CONFIRMED          or  --(not paid in time)--> EXPIRED  or --(cancel)--> CANCELLED.
 *
 * Double booking is prevented in three layers:
 *  1. every write takes a row lock on the center (SELECT ... FOR UPDATE), so two requests for the same
 *     center are processed one after the other, never at the same time;
 *  2. under that lock an overlap query rejects any date range that clashes with a CONFIRMED booking or an
 *     unexpired PENDING hold;
 *  3. the check is repeated when the payment is verified ("re-verify at confirmation").
 */
@Service
@Transactional(readOnly = true)
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    private final BookingRepository bookingRepository;
    private final CenterRequestRepository requestRepository;
    private final CenterRepository centerRepository;
    private final AvailabilityService availabilityService;
    private final NotificationService notificationService;
    private final int holdMinutes;

    public BookingService(BookingRepository bookingRepository, CenterRequestRepository requestRepository,
                          CenterRepository centerRepository, AvailabilityService availabilityService,
                          NotificationService notificationService,
                          @Value("${booking.hold-minutes:15}") int holdMinutes) {
        this.bookingRepository = bookingRepository;
        this.requestRepository = requestRepository;
        this.centerRepository = centerRepository;
        this.availabilityService = availabilityService;
        this.notificationService = notificationService;
        this.holdMinutes = holdMinutes;
    }

    // ---------- create / cancel ----------

    /** Step 1 of the booking: reserve the dates. Calling it again for the same request returns the same booking. */
    @Transactional
    public BookingDto createBookingFromRequest(UUID requestId, AuthUser me) {
        CenterRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found"));
        if (!request.getClient().getId().equals(me.id())) {
            throw new ForbiddenException("This request does not belong to you");
        }

        // lock first: everything below is then safe against a concurrent booking of the same center
        Center center = centerRepository.findByIdForUpdate(request.getCenter().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Center not found"));
        if (center.getStatus() != CenterStatus.APPROVED) {
            throw new ConflictException("This center is no longer available or does not exist");
        }

        // page reload / retry after a declined card: reuse the reservation that is still being paid for
        if (request.getStatus() == RequestStatus.CONVERTED) {
            Booking existing = bookingRepository
                    .findFirstByRequest_IdAndStatusOrderByCreatedAtDesc(requestId, BookingStatus.PENDING)
                    .orElseThrow(() -> new ConflictException("Request not found or not approved"));
            if (!availabilityService.isFree(center.getId(), existing.getStartDate(), existing.getEndDate(),
                    existing.getId())) {
                throw new ConflictException("This center is no longer available for the selected dates");
            }
            existing.setHoldExpiresAt(LocalDateTime.now().plusMinutes(holdMinutes));
            return BookingDto.from(bookingRepository.save(existing));
        }
        if (request.getStatus() != RequestStatus.APPROVED) {
            throw new ConflictException("Request not found or not approved");
        }

        DurationPlan plan = request.getDuration();
        BigDecimal totalPrice = calculatePrice(center, plan);

        LocalDate today = LocalDate.now();
        LocalDate preferred = request.getPreferredJoiningDate();
        LocalDate startDate = (preferred != null && !preferred.isBefore(today)) ? preferred : today;
        LocalDate endDate = startDate.plusMonths(plan.getMonths());

        if (!availabilityService.isFree(center.getId(), startDate, endDate, null)) {
            throw new ConflictException("This center is no longer available for the selected dates");
        }

        Booking booking = Booking.builder()
                .center(center)
                .client(request.getClient())
                .request(request)
                .plan(plan)
                .startDate(startDate)
                .endDate(endDate)
                .durationDays(Math.toIntExact(ChronoUnit.DAYS.between(startDate, endDate)))
                .seats(request.getSeatsRequired() != null ? request.getSeatsRequired() : 1)
                .totalPrice(totalPrice)
                .status(BookingStatus.PENDING)
                .paymentStatus(BookingPaymentStatus.UNPAID)
                .holdExpiresAt(LocalDateTime.now().plusMinutes(holdMinutes))
                .build();

        request.setStatus(RequestStatus.CONVERTED);
        requestRepository.save(request);
        return BookingDto.from(bookingRepository.save(booking));
    }

    /** A client gives up on an unpaid reservation: the dates are released immediately. */
    @Transactional
    public BookingDto cancelMyPendingBooking(UUID bookingId, AuthUser me) {
        Booking booking = loadBooking(bookingId);
        if (!booking.getClient().getId().equals(me.id())) {
            throw new ForbiddenException("This booking does not belong to you");
        }
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new ConflictException("Only an unpaid reservation can be cancelled here");
        }
        release(booking, BookingStatus.CANCELLED);
        return BookingDto.from(booking);
    }

    // ---------- called by PaymentService ----------

    /**
     * Final step after a VERIFIED payment: re-check the dates under the center lock and confirm.
     * Returns false (and cancels the reservation) if somebody else got the dates in the meantime,
     * so the caller can report "not charged" instead of silently double-booking.
     */
    @Transactional
    public boolean confirmAfterPayment(Booking booking) {
        Center center = centerRepository.findByIdForUpdate(booking.getCenter().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Center not found"));

        boolean confirmable = booking.getStatus() == BookingStatus.PENDING || booking.getStatus() == BookingStatus.EXPIRED;
        boolean free = confirmable && center.getStatus() == CenterStatus.APPROVED
                && availabilityService.isFree(center.getId(), booking.getStartDate(), booking.getEndDate(),
                booking.getId());
        if (!free) {
            if (booking.getStatus() == BookingStatus.PENDING || booking.getStatus() == BookingStatus.EXPIRED) {
                release(booking, BookingStatus.CANCELLED);
            }
            return false;
        }

        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setPaymentStatus(BookingPaymentStatus.PAID);
        booking.setHoldExpiresAt(null);
        bookingRepository.save(booking);
        availabilityService.refreshCenterAvailability(center);   // OCCUPIED if the stay starts today
        return true;
    }

    // ---------- admin ----------

    /** Admin-only. Ending or cancelling a confirmed booking frees the center again. */
    @Transactional
    public BookingDto updateBookingStatus(UUID bookingId, BookingStatus newStatus) {
        if (!Set.of(BookingStatus.CANCELLED, BookingStatus.COMPLETED, BookingStatus.REJECTED).contains(newStatus)) {
            throw new BadRequestException("Admins can only set CANCELLED, COMPLETED or REJECTED");
        }
        Booking booking = loadBooking(bookingId);
        BookingStatus old = booking.getStatus();
        if (old != BookingStatus.PENDING && old != BookingStatus.CONFIRMED) {
            throw new ConflictException("A " + old + " booking cannot be changed");
        }
        centerRepository.findByIdForUpdate(booking.getCenter().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Center not found"));
        release(booking, newStatus);

        if (newStatus != BookingStatus.COMPLETED) {
            String msg = "Your booking at " + booking.getCenter().getName() + " was " + newStatus.name().toLowerCase()
                    + " by an administrator.";
            notificationService.notify(booking.getClient(), NotificationType.BOOKING_CANCELLED,
                    "Booking " + newStatus.name().toLowerCase(), msg, "/client/bookings");
            notificationService.notify(booking.getCenter().getOwner(), NotificationType.BOOKING_CANCELLED,
                    "Booking " + newStatus.name().toLowerCase(),
                    "A booking at " + booking.getCenter().getName() + " was " + newStatus.name().toLowerCase() + ".",
                    "/partner/bookings");
        }
        return BookingDto.from(booking);
    }

    // ---------- reading ----------

    /** Admin sees all bookings, a partner sees bookings at their centers, a client sees their own. */
    public List<BookingDto> getBookingsFor(AuthUser me) {
        List<Booking> bookings;
        if (me.isAdmin()) {
            bookings = bookingRepository.findAll();
        } else if (me.isPartner()) {
            bookings = bookingRepository.findByCenter_Owner_IdOrderByCreatedAtDesc(me.id());
        } else {
            bookings = bookingRepository.findByClient_IdOrderByCreatedAtDesc(me.id());
        }
        return bookings.stream().map(BookingDto::from).toList();
    }

    public BookingDto getBookingById(UUID id, AuthUser me) {
        Booking booking = loadBooking(id);
        boolean allowed = me.isAdmin()
                || booking.getClient().getId().equals(me.id())
                || booking.getCenter().getOwner().getId().equals(me.id());
        if (!allowed) {
            throw new ForbiddenException("You are not allowed to view this booking");
        }
        return BookingDto.from(booking);
    }

    public List<BookingDto> getBookingsByClient(UUID clientId, AuthUser me) {
        if (!me.isAdmin() && !me.id().equals(clientId)) {
            throw new ForbiddenException("You can only view your own bookings");
        }
        return bookingRepository.findByClient_IdOrderByCreatedAtDesc(clientId).stream()
                .map(BookingDto::from).toList();
    }

    public List<BookingDto> getBookingsByCenter(UUID centerId, AuthUser me) {
        Center center = centerRepository.findById(centerId)
                .orElseThrow(() -> new ResourceNotFoundException("Center not found"));
        if (!me.isAdmin() && !center.getOwner().getId().equals(me.id())) {
            throw new ForbiddenException("You can only view bookings of your own centers");
        }
        return bookingRepository.findByCenter_IdOrderByCreatedAtDesc(centerId).stream()
                .map(BookingDto::from).toList();
    }

    // ---------- scheduled maintenance (see BookingMaintenanceJob) ----------

    /** Reservations that were not paid in time give their dates back. */
    @Transactional
    public int expireStaleHolds() {
        LocalDateTime now = LocalDateTime.now();
        int expired = 0;
        for (Booking booking : bookingRepository.findByStatusAndHoldExpiresAtBefore(BookingStatus.PENDING, now)) {
            // guarded UPDATE: does nothing if a payment confirmed this booking a moment ago
            if (bookingRepository.expireIfStillPending(booking.getId(), now) == 1) {
                restoreRequest(booking);
                notificationService.notify(booking.getClient(), NotificationType.BOOKING_EXPIRED,
                        "Reservation expired",
                        "Your reservation at " + booking.getCenter().getName()
                                + " was not paid in time. You can start the booking again from your approved requests.",
                        "/client/approved");
                expired++;
            }
        }
        if (expired > 0) {
            log.info("Released {} unpaid reservation(s)", expired);
        }
        return expired;
    }

    /** Daily: finish bookings that ended, and mark centers occupied when a confirmed stay begins today. */
    @Transactional
    public void runDailyMaintenance() {
        LocalDate today = LocalDate.now();
        for (Booking booking : bookingRepository.findByStatusAndEndDateLessThanEqual(BookingStatus.CONFIRMED, today)) {
            booking.setStatus(BookingStatus.COMPLETED);
            bookingRepository.save(booking);
            availabilityService.refreshCenterAvailability(booking.getCenter());
        }
        for (Booking booking : bookingRepository.findByStatusAndStartDateLessThanEqualAndEndDateGreaterThan(
                BookingStatus.CONFIRMED, today, today)) {
            availabilityService.refreshCenterAvailability(booking.getCenter());
        }
    }

    // ---------- pricing ----------

    /**
     * Rule kept from Phase 1: the price is for the whole center (a booking is exclusive), not per seat.
     * YEARLY uses the yearly price if the partner set one, otherwise monthly x 12.
     */
    BigDecimal calculatePrice(Center center, DurationPlan plan) {
        BigDecimal monthly = center.getMonthlyPrice();
        BigDecimal price;
        if (plan == DurationPlan.YEARLY && center.getYearlyPrice() != null) {
            price = center.getYearlyPrice();
        } else if (monthly != null) {
            price = monthly.multiply(BigDecimal.valueOf(plan.getMonths()));
        } else {
            throw new ConflictException("Pricing is not configured for this center yet");
        }
        return price.setScale(2, RoundingMode.HALF_UP);
    }

    // ---------- helpers ----------

    private Booking loadBooking(UUID id) {
        return bookingRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
    }

    /** Moves a booking to a final state and gives its dates back. Caller holds the center lock. */
    private void release(Booking booking, BookingStatus newStatus) {
        BookingStatus old = booking.getStatus();
        booking.setStatus(newStatus);
        booking.setHoldExpiresAt(null);
        bookingRepository.save(booking);
        if (old == BookingStatus.PENDING || old == BookingStatus.EXPIRED) {
            restoreRequest(booking);
        }
        if (old == BookingStatus.CONFIRMED) {
            availabilityService.refreshCenterAvailability(booking.getCenter());
        }
    }

    /** An unpaid booking is gone, so the client's approved request becomes usable again. */
    private void restoreRequest(Booking booking) {
        CenterRequest request = booking.getRequest();
        if (request == null || request.getStatus() != RequestStatus.CONVERTED) {
            return;
        }
        boolean anotherOpenRequest = requestRepository.existsByClient_IdAndCenter_IdAndStatusIn(
                booking.getClient().getId(), booking.getCenter().getId(),
                EnumSet.of(RequestStatus.PENDING, RequestStatus.APPROVED));
        request.setStatus(anotherOpenRequest ? RequestStatus.CANCELLED : RequestStatus.APPROVED);
        requestRepository.save(request);
    }
}
