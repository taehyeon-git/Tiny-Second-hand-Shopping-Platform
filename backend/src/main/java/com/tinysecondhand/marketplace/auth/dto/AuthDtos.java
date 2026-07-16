package com.tinysecondhand.marketplace.auth.dto;

import com.tinysecondhand.marketplace.user.entity.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class AuthDtos {
    private AuthDtos() {}

    public record SignUpRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9_]{4,30}$", message = "아이디는 영문, 숫자, 밑줄 4~30자여야 합니다.") String loginId,
            @NotBlank @Size(min = 10, max = 72) String password,
            @NotBlank @Pattern(regexp = "^[가-힣A-Za-z0-9_ ]{2,20}$", message = "닉네임은 2~20자여야 합니다.") String nickname,
            @Size(max = 100) String region) {}

    public record LoginRequest(
            @NotBlank @Size(max = 255) String loginIdOrEmail,
            @NotBlank @Size(max = 72) String password) {}

    public record PasswordChangeRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 10, max = 72) String newPassword) {}

    public record PasswordResetRequest(@NotBlank @Email String email) {}

    public record PasswordResetConfirmRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 10, max = 72) String newPassword) {}

    public record UserSession(
            Long id,
            String email,
            String loginId,
            String nickname,
            UserRole role,
            String status,
            String region,
            Instant lastLoginAt) {}

    public record AvailabilityResponse(boolean available) {}

    public record MessageResponse(String message) {}
}
