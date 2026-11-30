package com.its.backend.controller;

import com.its.backend.dto.BookingDto;
import com.its.backend.enums.BookingStatus;
import com.its.backend.security.AuthUser;
import com.its.backend.service.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    /** Role-aware: admin = all, partner = bookings at own centers, client = own bookings. */
    @GetMapping
    public List<BookingDto> getBookings(@AuthenticationPrincipal AuthUser me) {
        return bookingService.getBookingsFor(me);
    }

    @GetMapping("/{id}")
    public BookingDto getBookingById(@PathVariable UUID id, @AuthenticationPrincipal AuthUser me) {
        return bookingService.getBookingById(id, me);
    }

    @GetMapping("/client/{clientId}")
    @PreAuthorize("hasAnyRole('CLIENT','ADMIN')")
    public List<BookingDto> getBookingsByClient(@PathVariable UUID clientId, @AuthenticationPrincipal AuthUser me) {
        return bookingService.getBookingsByClient(clientId, me);
    }

    @GetMapping("/center/{centerId}")
    @PreAuthorize("hasAnyRole('PARTNER','ADMIN')")
    public List<BookingDto> getBookingsByCenter(@PathVariable UUID centerId, @AuthenticationPrincipal AuthUser me) {
        return bookingService.getBookingsByCenter(centerId, me);
    }

    @PostMapping("/from-request/{requestId}")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<BookingDto> createBookingFromRequest(@PathVariable UUID requestId,
                                                               @AuthenticationPrincipal AuthUser me) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.createBookingFromRequest(requestId, me));
    }

    /** The client gives up an unpaid reservation (the dates become free again). */
    @PutMapping("/{id}/cancel")
    @PreAuthorize("hasRole('CLIENT')")
    public BookingDto cancelPendingBooking(@PathVariable UUID id, @AuthenticationPrincipal AuthUser me) {
        return bookingService.cancelMyPendingBooking(id, me);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public BookingDto updateBookingStatus(@PathVariable UUID id, @RequestParam BookingStatus status) {
        return bookingService.updateBookingStatus(id, status);
    }
}
