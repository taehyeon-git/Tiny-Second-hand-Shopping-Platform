package com.tinysecondhand.marketplace.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class PaymentDtos {
    private PaymentDtos() {}

    public record ProviderConfigResponse(
            String provider,
            boolean testMode,
            String clientKey) {}

    public record TossPrepareRequest(@NotNull Long transactionId) {}

    public record TossPrepareResponse(
            Long paymentId,
            Long transactionId,
            String clientKey,
            String customerKey,
            String orderId,
            String orderName,
            long amount,
            String currency,
            String successUrl,
            String failUrl,
            Instant expiresAt) {}

    public record TossConfirmRequest(
            @NotBlank @Size(max = 200) String paymentKey,
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9_-]{6,64}$") String orderId,
            @Positive long amount) {}

    public record TossFailRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9_-]{6,64}$") String orderId,
            @NotBlank @Pattern(regexp = "^[A-Z0-9_]{2,80}$") String code,
            @Size(max = 300) String message) {}

    public record PaymentStatusResponse(
            Long id,
            Long transactionId,
            String provider,
            String providerPaymentId,
            String providerOrderId,
            long amount,
            String currency,
            String status,
            String providerStatus,
            Instant paidAt,
            Instant expiresAt) {}

    public record TossWebhookRequest(
            @NotBlank @Pattern(regexp = "^PAYMENT_STATUS_CHANGED$")
                    String eventType,
            @NotNull TossWebhookPayment data) {}

    public record TossWebhookPayment(
            @NotBlank @Size(max = 200) String paymentKey,
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9_-]{6,64}$") String orderId,
            @NotBlank @Pattern(regexp = "^[A-Z_]{2,40}$") String status,
            @Positive long totalAmount) {}

    public record TossWebhookResponse(String transmissionId, boolean duplicate, Instant processedAt) {}
}
