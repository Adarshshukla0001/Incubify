package com.its.backend.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

public record VerifyPaymentRequest(
        @NotBlank(message = "gatewayPaymentId is required") String gatewayPaymentId,
        @NotBlank(message = "signature is required") String signature,
        @AssertTrue(message = "You must accept the terms and conditions") boolean acceptedTerms) {
}
