package com.its.backend.service;

import com.its.backend.dto.PaymentDto;
import com.its.backend.dto.VerifyPaymentRequest;
import com.its.backend.enums.BookingPaymentStatus;
import com.its.backend.enums.BookingStatus;
import com.its.backend.enums.NotificationType;
import com.its.backend.enums.PaymentStatus;
import com.its.backend.enums.Role;
import com.its.backend.exception.ConflictException;
import com.its.backend.exception.ForbiddenException;
import com.its.backend.exception.PaymentDeclinedException;
import com.its.backend.model.Booking;
import com.its.backend.model.Center;
import com.its.backend.model.Payment;
import com.its.backend.model.User;
import com.its.backend.repository.BookingRepository;
import com.its.backend.repository.PaymentRepository;
import com.its.backend.security.AuthUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Payment verification rules: only a genuine gateway signature may confirm a booking. */
class PaymentServiceTest {

    private PaymentRepository paymentRepository;
    private BookingRepository bookingRepository;
    private DummyPaymentGateway gateway;
    private BookingService bookingService;
    private AgreementService agreementService;
    private NotificationService notificationService;
    private PaymentService service;

    private User client;
    private Booking booking;
    private Payment payment;
    private AuthUser me;

    @BeforeEach
    void setUp() {
        paymentRepository = mock(PaymentRepository.class);
        bookingRepository = mock(BookingRepository.class);
        gateway = new DummyPaymentGateway("", "a-jwt-secret-that-is-long-enough-for-tests");
        bookingService = mock(BookingService.class);
        agreementService = mock(AgreementService.class);
        notificationService = mock(NotificationService.class);
        service = new PaymentService(paymentRepository, bookingRepository, gateway, bookingService,
                agreementService, notificationService);

        client = TestData.user(Role.CLIENT, "Asha Client");
        User owner = TestData.user(Role.PARTNER, "Pat Partner");
        Center center = TestData.center(owner, "1000");
        booking = Booking.builder().center(center).client(client)
                .startDate(LocalDate.now().plusDays(3)).endDate(LocalDate.now().plusDays(33))
                .status(BookingStatus.PENDING).paymentStatus(BookingPaymentStatus.UNPAID)
                .totalPrice(new BigDecimal("1000.00")).holdExpiresAt(LocalDateTime.now().plusMinutes(10)).build();
        booking.setId(UUID.randomUUID());

        payment = Payment.builder().booking(booking).amount(new BigDecimal("1000.00")).provider("DUMMY")
                .status(PaymentStatus.CREATED).orderRef("order_test1").gatewayPaymentId("pay_test1").build();
        payment.setId(UUID.randomUUID());

        me = new AuthUser(client.getId(), client.getEmail(), Role.CLIENT);
        when(paymentRepository.findById(payment.getId())).thenReturn(Optional.of(payment));
    }

    private VerifyPaymentRequest request(String signature) {
        return new VerifyPaymentRequest("pay_test1", signature, true);
    }

    @Test
    void genuineSignatureConfirmsBookingAndCreatesAgreement() {
        when(bookingService.confirmAfterPayment(booking)).thenReturn(true);

        PaymentDto dto = service.verify(payment.getId(), request(gateway.sign("order_test1", "pay_test1")), me);

        assertEquals(PaymentStatus.SUCCESS, dto.status());
        assertNotNull(payment.getPaidAt());
        verify(agreementService).createForBooking(any(Booking.class), any(LocalDateTime.class));
        // one notification for the client, one for the partner
        verify(notificationService, times(2)).notify(any(User.class), any(NotificationType.class),
                anyString(), anyString(), anyString());
    }

    @Test
    void forgedSignatureIsRejectedAndNothingIsConfirmed() {
        assertThrows(PaymentDeclinedException.class, () -> service.verify(payment.getId(), request("forged"), me));

        assertEquals(PaymentStatus.FAILED, payment.getStatus());
        assertEquals(BookingPaymentStatus.FAILED, booking.getPaymentStatus());
        verify(bookingService, never()).confirmAfterPayment(any(Booking.class));
        verify(agreementService, never()).createForBooking(any(Booking.class), any(LocalDateTime.class));
    }

    @Test
    void signatureOfADifferentPaymentIdIsRejected() {
        String otherSignature = gateway.sign("order_test1", "pay_other");
        assertThrows(PaymentDeclinedException.class,
                () -> service.verify(payment.getId(), new VerifyPaymentRequest("pay_other", otherSignature, true), me));
        verify(bookingService, never()).confirmAfterPayment(any(Booking.class));
    }

    @Test
    void paymentIsFailedWhenDatesWereTakenDuringPayment() {
        when(bookingService.confirmAfterPayment(booking)).thenReturn(false);

        ConflictException ex = assertThrows(ConflictException.class,
                () -> service.verify(payment.getId(), request(gateway.sign("order_test1", "pay_test1")), me));

        assertEquals(PaymentStatus.FAILED, payment.getStatus());
        assertEquals(true, ex.getMessage().contains("not captured"));
        verify(agreementService, never()).createForBooking(any(Booking.class), any(LocalDateTime.class));
    }

    @Test
    void verifyingTwiceIsHarmless() {
        payment.setStatus(PaymentStatus.SUCCESS);

        PaymentDto dto = service.verify(payment.getId(), request("anything"), me);

        assertEquals(PaymentStatus.SUCCESS, dto.status());
        verify(bookingService, never()).confirmAfterPayment(any(Booking.class));
    }

    @Test
    void anotherClientCannotVerifyMyPayment() {
        AuthUser stranger = new AuthUser(UUID.randomUUID(), "x@example.com", Role.CLIENT);
        assertThrows(ForbiddenException.class,
                () -> service.verify(payment.getId(), request(gateway.sign("order_test1", "pay_test1")), stranger));
    }

    @Test
    void cannotInitiatePaymentForAnExpiredReservation() {
        booking.setHoldExpiresAt(LocalDateTime.now().minusMinutes(1));
        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));

        assertThrows(ConflictException.class, () -> service.initiate(booking.getId(), me));
        verify(paymentRepository, never()).save(any(Payment.class));
    }
}
