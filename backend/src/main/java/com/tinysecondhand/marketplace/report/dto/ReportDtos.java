package com.tinysecondhand.marketplace.report.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class ReportDtos {
    private ReportDtos() {}

    public record ReportRequest(
            @NotBlank String targetType,
            @NotNull Long targetId,
            @NotBlank String reportType,
            @NotBlank @Size(min = 10, max = 2000) String reason) {}

    public record ReportResponse(
            Long id,
            Long reporterId,
            String targetType,
            Long targetId,
            String reportType,
            String reason,
            String status,
            int riskScore,
            String resolution,
            List<AttachmentResponse> attachments,
            Instant createdAt) {}

    public record AttachmentResponse(
            Long id, String url, String contentType, long sizeBytes, Instant createdAt) {}

    public record ResolveRequest(
            boolean approved,
            @NotBlank @Size(min = 5, max = 2000) String resolution,
            @Size(max = 30) String action) {}

    public record DisputeRequest(
            @NotNull Long transactionId,
            @NotBlank @Size(min = 10, max = 2000) String reason) {}

    public record DisputeResponse(
            Long id,
            Long transactionId,
            Long openedBy,
            String reason,
            String status,
            String resolution,
            Instant createdAt) {}

    public record ResolveDisputeRequest(
            @NotBlank @Size(min = 5, max = 2000) String resolution,
            @NotBlank @Size(max = 30) String action) {}
}
