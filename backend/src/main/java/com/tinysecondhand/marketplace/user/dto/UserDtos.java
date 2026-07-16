package com.tinysecondhand.marketplace.user.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

public final class UserDtos {
    private UserDtos() {}

    public record ProfileResponse(
            Long id,
            String nickname,
            String bio,
            String region,
            String profileImageUrl,
            BigDecimal averageRating,
            int reviewCount,
            Instant joinedAt) {}

    public record ProfileUpdateRequest(
            @Size(max = 500) String bio,
            @Size(max = 100) String region,
            @DecimalMin("-90.0") @DecimalMax("90.0") BigDecimal latitude,
            @DecimalMin("-180.0") @DecimalMax("180.0") BigDecimal longitude,
            @Pattern(regexp = "^[가-힣A-Za-z0-9_ ]{2,20}$") String nickname) {}

    public record BlockedUserResponse(Long id, String nickname, Instant blockedAt) {}
}
