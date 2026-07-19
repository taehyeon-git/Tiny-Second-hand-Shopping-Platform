package com.tinysecondhand.marketplace.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class PaymentWebhookDtos {
    private PaymentWebhookDtos() {}

    public record Request(
            @NotBlank @Size(max = 120) String providerEventId,
            @NotNull Long paymentId,
            @NotBlank @Size(max = 120) String providerPaymentId,
            @NotNull Long transactionId,
            @Positive long amount,
            @NotBlank @Pattern(regexp = "^[A-Z_]{2,50}$") String eventType) {}

    public record Response(
            Long eventId,
            String providerEventId,
            boolean duplicate,
            Instant processedAt) {}
}
