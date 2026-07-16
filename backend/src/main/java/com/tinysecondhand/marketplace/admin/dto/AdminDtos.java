package com.tinysecondhand.marketplace.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AdminDtos {
    private AdminDtos() {}

    public record Dashboard(
            long totalUsers,
            long activeUsers,
            long suspendedUsers,
            long totalProducts,
            long onSaleProducts,
            long soldProducts,
            long requestedTrades,
            long completedTrades,
            long paidPayments,
            long failedPayments,
            long totalReports,
            long pendingReports) {}

    public record SanctionRequest(
            @NotBlank String action,
            @NotBlank @Size(min = 5, max = 1000) String reason) {}

    public record ProductModerationRequest(
            @NotBlank String action,
            @NotBlank @Size(min = 5, max = 1000) String reason) {}

    public record ModerationRequest(
            @NotBlank @Size(max = 30) String action,
            @NotBlank @Size(min = 5, max = 1000) String reason) {}

    public record KeywordRequest(
            @NotBlank @Size(max = 100) String keyword,
            @Min(0) @Max(100) int severity,
            boolean enabled) {}

    public record KeywordResponse(Long id, String keyword, int severity, boolean enabled) {}

    public record UserSummary(
            Long id,
            String email,
            String loginId,
            String nickname,
            String role,
            String status,
            java.time.Instant lastLoginAt,
            java.time.Instant createdAt) {}

    public record ProductSummary(
            Long id,
            String title,
            String sellerNickname,
            long price,
            String saleStatus,
            String hiddenReason,
            java.time.Instant createdAt) {}

    public record TransactionSummary(
            Long id, String productTitle, String buyerNickname, String sellerNickname,
            String status, long agreedPrice, String tradeMethod, java.time.Instant createdAt) {}

    public record PaymentSummary(
            Long id, Long transactionId, String provider, String providerPaymentId,
            long amount, String status, java.time.Instant paidAt, java.time.Instant createdAt) {}

    public record RefundSummary(
            Long id, Long paymentId, long amount, String status, String reason,
            String providerRefundId, java.time.Instant createdAt) {}

    public record ReviewSummary(
            Long id, Long transactionId, String reviewerNickname, String revieweeNickname,
            int rating, String content, boolean visible, java.time.Instant createdAt) {}

    public record PublicChannelSummary(
            Long id, String type, String referenceKey, String name, boolean locked) {}

    public record PublicMessageSummary(
            Long id, Long channelId, String channelName, String senderNickname,
            String content, java.time.Instant createdAt) {}

    public record AuditResponse(
            Long id,
            Long actorId,
            String action,
            String targetType,
            Long targetId,
            String reason,
            String beforeState,
            String afterState,
            java.time.Instant createdAt) {}
}
