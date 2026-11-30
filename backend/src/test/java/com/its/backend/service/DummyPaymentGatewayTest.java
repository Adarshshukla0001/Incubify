package com.its.backend.service;

import com.its.backend.dto.CardPaymentRequest;
import com.its.backend.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DummyPaymentGatewayTest {

    private final DummyPaymentGateway gateway = new DummyPaymentGateway("", "a-jwt-secret-that-is-long-enough-for-tests");
    private final String validExpiry = String.format("12/%02d", (LocalDate.now().getYear() + 2) % 100);

    private CardPaymentRequest card(String number, String expiry) {
        return new CardPaymentRequest("Test User", number, expiry, "123");
    }

    @Test
    void successTestCardIsCharged() {
        DummyPaymentGateway.ChargeResult result = gateway.charge(card("4242 4242 4242 4242", validExpiry));
        assertTrue(result.success());
        assertTrue(result.gatewayPaymentId().startsWith("pay_"));
        assertEquals("4242", result.cardLast4());
    }

    @Test
    void declinedTestCardsFailWithReason() {
        DummyPaymentGateway.ChargeResult declined = gateway.charge(card("4000000000000002", validExpiry));
        assertFalse(declined.success());
        assertTrue(declined.failureReason().toLowerCase().contains("declined"));

        DummyPaymentGateway.ChargeResult noFunds = gateway.charge(card("4000000000009995", validExpiry));
        assertFalse(noFunds.success());
    }

    @Test
    void realLookingCardsAreRefusedInTheDemo() {
        // valid checksum but not one of the documented test cards
        assertThrows(BadRequestException.class, () -> gateway.charge(card("5555555555554444", validExpiry)));
    }

    @Test
    void invalidNumberOrExpiredCardIsRejected() {
        assertThrows(BadRequestException.class, () -> gateway.charge(card("4242424242424241", validExpiry)));
        assertThrows(BadRequestException.class, () -> gateway.charge(card("4242424242424242", "01/20")));
    }

    @Test
    void signatureCanOnlyBeVerifiedForTheSameOrderAndPayment() {
        String signature = gateway.sign("order_1", "pay_1");
        assertTrue(gateway.verify("order_1", "pay_1", signature));
        assertFalse(gateway.verify("order_2", "pay_1", signature));
        assertFalse(gateway.verify("order_1", "pay_2", signature));
        assertFalse(gateway.verify("order_1", "pay_1", signature.substring(1) + "0"));
        assertFalse(gateway.verify("order_1", "pay_1", null));
    }

    @Test
    void differentSecretsGiveDifferentSignatures() {
        DummyPaymentGateway other = new DummyPaymentGateway("another-secret", "a-jwt-secret-that-is-long-enough-for-tests");
        assertNotEquals(gateway.sign("o", "p"), other.sign("o", "p"));
    }

    @Test
    void luhnCheck() {
        assertTrue(DummyPaymentGateway.passesLuhn("4242424242424242"));
        assertFalse(DummyPaymentGateway.passesLuhn("4242424242424241"));
    }
}
