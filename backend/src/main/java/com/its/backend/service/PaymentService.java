package com.its.backend.service;

import com.its.backend.dto.CardPaymentRequest;
import com.its.backend.dto.PayResultDto;
import com.its.backend.dto.PaymentDto;
import com.its.backend.dto.VerifyPaymentRequest;
import com.its.backend.enums.BookingPaymentStatus;
import com.its.backend.enums.BookingStatus;
import com.its.backend.enums.NotificationType;
import com.its.backend.enums.PaymentStatus;
import com.its.backend.exception.ConflictException;
import com.its.backend.exception.ForbiddenException;
import com.its.backend.exception.PaymentDeclinedException;
import com.its.backend.exception.ResourceNotFoundException;
import com.its.backend.model.Booking;
import com.its.backend.model.Payment;
import com.its.backend.repository.BookingRepository;
import com.its.backend.repository.PaymentRepository;
import com.its.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Payment flow (same shape as Razorpay test mode):
 *   initiate -> pay (gateway charges the test card, returns id + signature) -> verify (WE check the signature).
 * A booking is confirmed ONLY by verify(), never because the browser says "paid".
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final DummyPaymentGateway gateway;
    private final BookingService bookingService;
    private final AgreementService agreementService;
    private final NotificationService notificationService;

    /** Creates the payment order for a reserved booking (or returns the unfinished one). */
    @Transactional
    public PaymentDto initiate(UUID bookingId, AuthUser me) {
        Booking booking = loadOwnBooking(bookingId, me);
        requireOpenReservation(booking);

        Optional<Payment> last = paymentRepository.findFirstByBooking_IdOrderByCreatedAtDesc(bookingId);
        if (last.isPresent() && last.get().getStatus() == PaymentStatus.CREATED) {
            return PaymentDto.from(last.get());
        }
        Payment payment = Payment.builder()
                .booking(booking)
                .amount(booking.getTotalPrice())
                .currency("INR")
                .provider(DummyPaymentGateway.PROVIDER)
                .status(PaymentStatus.CREATED)
                .orderRef(gateway.newOrderRef())
                .build();
        return PaymentDto.from(paymentRepository.save(payment));
    }

    /** The customer pays at the (dummy) gateway. A decline is stored as FAILED, so no rollback for it. */
    @Transactional(noRollbackFor = PaymentDeclinedException.class)
    public PayResultDto pay(UUID paymentId, CardPaymentRequest card, AuthUser me) {
        Payment payment = loadOwnPayment(paymentId, me);
        if (payment.getStatus() != PaymentStatus.CREATED) {
            throw new ConflictException("This payment was already processed");
        }
        Booking booking = payment.getBooking();
        requireOpenReservation(booking);

        DummyPaymentGateway.ChargeResult result = gateway.charge(card);
        payment.setCardBrand(result.cardBrand());
        payment.setCardLast4(result.cardLast4());

        if (!result.success()) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason(result.failureReason());
            booking.setPaymentStatus(BookingPaymentStatus.FAILED);
            paymentRepository.save(payment);
            bookingRepository.save(booking);
            notificationService.notify(booking.getClient(), NotificationType.PAYMENT_FAILED, "Payment failed",
                    "Your payment for " + booking.getCenter().getName() + " failed: " + result.failureReason()
                            + ". Your reservation is still held, please try again.", "/client/approved");
            throw new PaymentDeclinedException(result.failureReason());
        }

        payment.setGatewayPaymentId(result.gatewayPaymentId());
        paymentRepository.save(payment);
        return new PayResultDto(result.gatewayPaymentId(),
                gateway.sign(payment.getOrderRef(), result.gatewayPaymentId()),
                result.cardBrand(), result.cardLast4());
    }

    /**
     * Verifies the gateway signature, re-checks the dates, then in ONE transaction: marks the payment paid,
     * confirms the booking, allocates the center and creates the agreement.
     */
    @Transactional(noRollbackFor = {PaymentDeclinedException.class, ConflictException.class})
    public PaymentDto verify(UUID paymentId, VerifyPaymentRequest request, AuthUser me) {
        Payment payment = loadOwnPayment(paymentId, me);
        if (payment.getStatus() == PaymentStatus.SUCCESS) {
            return PaymentDto.from(payment);                      // safe to call twice
        }
        if (payment.getStatus() != PaymentStatus.CREATED) {
            throw new ConflictException("This payment attempt has failed. Please start a new payment.");
        }
        Booking booking = payment.getBooking();

        boolean genuine = payment.getGatewayPaymentId() != null
                && payment.getGatewayPaymentId().equals(request.gatewayPaymentId())
                && gateway.verify(payment.getOrderRef(), request.gatewayPaymentId(), request.signature());
        if (!genuine) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Signature verification failed");
            booking.setPaymentStatus(BookingPaymentStatus.FAILED);
            paymentRepository.save(payment);
            bookingRepository.save(booking);
            throw new PaymentDeclinedException("Payment verification failed");
        }

        // re-verify availability at confirmation time (also covers a hold that expired while paying)
        if (!bookingService.confirmAfterPayment(booking)) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Dates no longer available");
            paymentRepository.save(payment);
            notificationService.notify(booking.getClient(), NotificationType.PAYMENT_FAILED, "Booking not completed",
                    "The dates for " + booking.getCenter().getName() + " were taken by another booking. "
                            + "Your payment was not captured.", "/dashboard");
            throw new ConflictException("This center is no longer available for the selected dates. "
                    + "Your payment was not captured, please choose other dates or another center.");
        }

        LocalDateTime now = LocalDateTime.now();
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setPaidAt(now);
        paymentRepository.save(payment);
        agreementService.createForBooking(booking, now);

        String amount = String.format(Locale.US, "%,.2f", payment.getAmount());
        notificationService.notify(booking.getClient(), NotificationType.PAYMENT_SUCCESS,
                "Payment successful, seat confirmed",
                "INR " + amount + " received for " + booking.getCenter().getName()
                        + ". Your agreement is ready to download.", "/client/bookings");
        notificationService.notify(booking.getCenter().getOwner(), NotificationType.BOOKING_RECEIVED,
                "New confirmed booking",
                booking.getClient().getName() + " booked " + booking.getCenter().getName() + " from "
                        + booking.getStartDate() + " to " + booking.getEndDate() + ".", "/partner/bookings");
        return PaymentDto.from(payment);
    }

    public List<PaymentDto> getPaymentsForBooking(UUID bookingId, AuthUser me) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        boolean allowed = me.isAdmin() || booking.getClient().getId().equals(me.id())
                || booking.getCenter().getOwner().getId().equals(me.id());
        if (!allowed) {
            throw new ForbiddenException("You are not allowed to view these payments");
        }
        return paymentRepository.findByBooking_IdOrderByCreatedAtDesc(bookingId).stream()
                .map(PaymentDto::from).toList();
    }

    // ---------- helpers ----------

    private Booking loadOwnBooking(UUID bookingId, AuthUser me) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        if (!booking.getClient().getId().equals(me.id())) {
            throw new ForbiddenException("This booking does not belong to you");
        }
        return booking;
    }

    private Payment loadOwnPayment(UUID paymentId, AuthUser me) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        if (!payment.getBooking().getClient().getId().equals(me.id())) {
            throw new ForbiddenException("This payment does not belong to you");
        }
        return payment;
    }

    private void requireOpenReservation(Booking booking) {
        boolean open = booking.getStatus() == BookingStatus.PENDING
                && booking.getHoldExpiresAt() != null
                && booking.getHoldExpiresAt().isAfter(LocalDateTime.now());
        if (!open) {
            throw new ConflictException("Your reservation is no longer active (it was cancelled, paid or expired). "
                    + "Please start the booking again.");
        }
    }
}
