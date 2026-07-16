package com.tinysecondhand.marketplace.trade.dto;

import com.tinysecondhand.marketplace.product.entity.TradeMethod;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class TradeDtos {
    private TradeDtos() {}

    public record PurchaseRequest(@NotNull Long productId, @NotNull TradeMethod tradeMethod) {}

    public record ReasonRequest(@NotBlank @Size(max = 500) String reason) {}

    public record TradeResponse(
            Long id,
            Long productId,
            String productTitle,
            Long buyerId,
            String buyerNickname,
            Long sellerId,
            String sellerNickname,
            TradeStatus status,
            TradeMethod tradeMethod,
            long agreedPrice,
            Instant createdAt,
            List<HistoryResponse> history) {}

    public record HistoryResponse(
            TradeStatus from, TradeStatus to, Long actorId, String reason, Instant createdAt) {}

    public record PaymentResponse(
            Long id,
            Long transactionId,
            String provider,
            String providerPaymentId,
            long amount,
            String status,
            Instant paidAt) {}

    public record DeliveryAddressRequest(
            @NotBlank @Size(max = 100) String recipientName,
            @NotBlank @Pattern(regexp = "^[0-9+ -]{8,20}$") String phone,
            @NotBlank @Pattern(regexp = "^[0-9-]{5,10}$") String postalCode,
            @NotBlank @Size(max = 300) String address,
            @Size(max = 200) String detailAddress) {}

    public record ShippingRequest(
            @NotBlank @Size(max = 80) String courier,
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9-]{6,40}$") String trackingNumber) {}

    public record DeliveryResponse(
            Long id,
            Long transactionId,
            String recipientName,
            String maskedPhone,
            String postalCode,
            String address,
            String detailAddress,
            String courier,
            String trackingNumber,
            String status) {}

    public record DirectScheduleRequest(
            @NotBlank @Size(max = 300) String location,
            @NotNull @Future Instant meetingAt) {}

    public record DirectScheduleResponse(
            Long id, Long transactionId, Long proposerId, String location, Instant meetingAt, String status) {}
}
