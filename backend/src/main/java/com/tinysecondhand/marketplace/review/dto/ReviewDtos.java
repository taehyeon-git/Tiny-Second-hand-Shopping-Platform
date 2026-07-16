package com.tinysecondhand.marketplace.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class ReviewDtos {
    private ReviewDtos() {}

    public record ReviewRequest(
            @NotNull Long transactionId,
            @Min(1) @Max(5) int rating,
            @NotBlank @Size(min = 2, max = 1000) String content) {}

    public record ReviewResponse(
            Long id,
            Long transactionId,
            Long reviewerId,
            String reviewerNickname,
            Long revieweeId,
            int rating,
            String content,
            Instant createdAt) {}
}
