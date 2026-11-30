package com.its.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Dummy-gateway card form. Only the documented TEST cards are accepted; nothing here is stored. */
public record CardPaymentRequest(
        @NotBlank(message = "Cardholder name is required") @Size(max = 100) String cardHolder,
        @NotBlank(message = "Card number is required") @Size(max = 30) String cardNumber,
        @NotBlank(message = "Expiry is required")
        @Pattern(regexp = "^(0[1-9]|1[0-2])/\\d{2}$", message = "Expiry must look like MM/YY") String expiry,
        @NotBlank(message = "CVV is required")
        @Pattern(regexp = "^\\d{3,4}$", message = "CVV must be 3 or 4 digits") String cvv) {
}
