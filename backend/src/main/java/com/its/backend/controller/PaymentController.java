package com.its.backend.controller;

import com.its.backend.dto.CardPaymentRequest;
import com.its.backend.dto.PayResultDto;
import com.its.backend.dto.PaymentDto;
import com.its.backend.dto.VerifyPaymentRequest;
import com.its.backend.security.AuthUser;
import com.its.backend.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    /** Step 1: create the payment order for a reserved booking. */
    @PostMapping("/booking/{bookingId}/initiate")
    @PreAuthorize("hasRole('CLIENT')")
    public PaymentDto initiate(@PathVariable UUID bookingId, @AuthenticationPrincipal AuthUser me) {
        return paymentService.initiate(bookingId, me);
    }

    /** Step 2 (dummy gateway): charge a TEST card; returns the id + signature to verify. */
    @PostMapping("/{paymentId}/pay")
    @PreAuthorize("hasRole('CLIENT')")
    public PayResultDto pay(@PathVariable UUID paymentId, @AuthenticationPrincipal AuthUser me,
                            @Valid @RequestBody CardPaymentRequest card) {
        return paymentService.pay(paymentId, card, me);
    }

    /** Step 3: our server verifies the signature, confirms the booking and creates the agreement. */
    @PostMapping("/{paymentId}/verify")
    @PreAuthorize("hasRole('CLIENT')")
    public PaymentDto verify(@PathVariable UUID paymentId, @AuthenticationPrincipal AuthUser me,
                             @Valid @RequestBody VerifyPaymentRequest request) {
        return paymentService.verify(paymentId, request, me);
    }

    @GetMapping("/booking/{bookingId}")
    public List<PaymentDto> getPaymentsForBooking(@PathVariable UUID bookingId, @AuthenticationPrincipal AuthUser me) {
        return paymentService.getPaymentsForBooking(bookingId, me);
    }
}
