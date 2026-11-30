package com.its.backend.dto;

/** What the (dummy) gateway hands back after a successful charge; the client must send it to /verify. */
public record PayResultDto(String gatewayPaymentId, String signature, String cardBrand, String cardLast4) {
}
