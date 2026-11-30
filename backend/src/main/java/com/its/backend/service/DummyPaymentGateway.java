package com.its.backend.service;

import com.its.backend.dto.CardPaymentRequest;
import com.its.backend.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.YearMonth;
import java.util.HexFormat;

/**
 * A pretend payment gateway that behaves like Razorpay/Stripe test mode, so the real flow can be shown
 * without any keys:
 *   1. our server creates an order           (orderRef)
 *   2. the customer "pays" at the gateway    -> gateway returns gatewayPaymentId + SIGNATURE
 *   3. our server VERIFIES the signature     -> only then is the payment trusted
 * The signature is HMAC-SHA256(orderRef|gatewayPaymentId) with a server-side secret, so the browser cannot forge it.
 * Only documented test cards are accepted, so nobody can type a real card number into a demo.
 */
@Component
public class DummyPaymentGateway {

    public static final String PROVIDER = "DUMMY";
    private static final String CARD_OK = "4242424242424242";
    private static final String CARD_DECLINED = "4000000000000002";
    private static final String CARD_NO_FUNDS = "4000000000009995";

    /** Outcome of charging a card. */
    public record ChargeResult(boolean success, String gatewayPaymentId, String cardBrand,
                               String cardLast4, String failureReason) {
    }

    private final SecretKeySpec keySpec;
    private final SecureRandom random = new SecureRandom();

    public DummyPaymentGateway(@Value("${payment.gateway-secret:}") String gatewaySecret,
                               @Value("${jwt.secret}") String jwtSecret) {
        // no extra configuration needed: derive the gateway key from the JWT secret unless one is given
        String secret = (gatewaySecret == null || gatewaySecret.isBlank())
                ? "dummy-gateway|" + jwtSecret : gatewaySecret;
        this.keySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String newOrderRef() {
        return "order_" + randomToken();
    }

    public ChargeResult charge(CardPaymentRequest card) {
        String digits = card.cardNumber().replaceAll("[\\s-]", "");
        if (!digits.matches("\\d{13,19}") || !passesLuhn(digits)) {
            throw new BadRequestException("Card number is not valid");
        }
        validateExpiry(card.expiry());

        String last4 = digits.substring(digits.length() - 4);
        String brand = digits.startsWith("4") ? "VISA" : "CARD";
        switch (digits) {
            case CARD_OK:
                return new ChargeResult(true, "pay_" + randomToken(), brand, last4, null);
            case CARD_DECLINED:
                return new ChargeResult(false, null, brand, last4, "Your card was declined (test card)");
            case CARD_NO_FUNDS:
                return new ChargeResult(false, null, brand, last4, "Insufficient funds (test card)");
            default:
                throw new BadRequestException("This is a demo payment. Use the test card 4242 4242 4242 4242 "
                        + "(success) or 4000 0000 0000 0002 (declined).");
        }
    }

    public String sign(String orderRef, String gatewayPaymentId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(keySpec);
            byte[] raw = mac.doFinal((orderRef + "|" + gatewayPaymentId).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(raw);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not compute payment signature", e);
        }
    }

    /** Constant-time comparison, so response timing leaks nothing about the expected signature. */
    public boolean verify(String orderRef, String gatewayPaymentId, String signature) {
        if (signature == null) {
            return false;
        }
        return MessageDigest.isEqual(sign(orderRef, gatewayPaymentId).getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8));
    }

    // ---------- helpers ----------

    private void validateExpiry(String expiry) {
        int month = Integer.parseInt(expiry.substring(0, 2));
        int year = 2000 + Integer.parseInt(expiry.substring(3, 5));
        if (YearMonth.of(year, month).isBefore(YearMonth.now())) {
            throw new BadRequestException("Card has expired");
        }
    }

    /** Standard card-number checksum (catches typos). */
    static boolean passesLuhn(String digits) {
        int sum = 0;
        boolean doubleIt = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (doubleIt) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
            doubleIt = !doubleIt;
        }
        return sum % 10 == 0;
    }

    private String randomToken() {
        byte[] bytes = new byte[7];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
