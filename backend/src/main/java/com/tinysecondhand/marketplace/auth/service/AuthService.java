package com.tinysecondhand.marketplace.auth.service;

import com.tinysecondhand.marketplace.auth.dto.AuthDtos;
import com.tinysecondhand.marketplace.auth.entity.PasswordResetToken;
import com.tinysecondhand.marketplace.auth.repository.PasswordResetTokenRepository;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.common.security.UserPrincipal;
import com.tinysecondhand.marketplace.common.security.UserSessionService;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.entity.UserProfile;
import com.tinysecondhand.marketplace.user.entity.UserRole;
import com.tinysecondhand.marketplace.user.entity.UserStatus;
import com.tinysecondhand.marketplace.user.repository.UserProfileRepository;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final EmailService emailService;
    private final UserSessionService sessions;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(
            UserRepository users,
            UserProfileRepository profiles,
            PasswordResetTokenRepository resetTokens,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy,
            EmailService emailService,
            UserSessionService sessions) {
        this.users = users;
        this.profiles = profiles;
        this.resetTokens = resetTokens;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.emailService = emailService;
        this.sessions = sessions;
    }

    @Transactional
    public AuthDtos.UserSession signUp(AuthDtos.SignUpRequest request) {
        passwordPolicy.validate(request.password());
        if (users.existsByEmailIgnoreCase(request.email())
                || users.existsByLoginIdIgnoreCase(request.loginId())
                || users.existsByNicknameIgnoreCase(request.nickname())) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE);
        }
        User user = users.save(new User(
                request.email(),
                request.loginId(),
                passwordEncoder.encode(request.password()),
                request.nickname(),
                UserRole.USER));
        UserProfile profile = profiles.save(new UserProfile(user, request.region()));
        return session(user, profile);
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public UserPrincipal authenticate(String identifier, String rawPassword) {
        User user = users.findByLoginIdIgnoreCaseOrEmailIgnoreCase(identifier, identifier)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));
        if (user.isTemporarilyLocked()) {
            throw new BusinessException(ErrorCode.ACCOUNT_LOCKED);
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.ACCOUNT_SUSPENDED);
        }
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            user.recordLoginFailure();
            users.save(user);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        user.recordLoginSuccess();
        users.save(user);
        return principal(user);
    }

    @Transactional(readOnly = true)
    public AuthDtos.UserSession me(Long userId) {
        User user = requireUser(userId);
        return session(user, profiles.findById(userId).orElse(null));
    }

    @Transactional
    public void changePassword(Long userId, AuthDtos.PasswordChangeRequest request) {
        User user = requireUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        passwordPolicy.validate(request.newPassword());
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        sessions.revokeAllAfterCommit(user.getLoginId());
    }

    @Transactional
    public void requestPasswordReset(String email) {
        users.findByEmailIgnoreCaseForUpdate(email).ifPresent(user -> {
            resetTokens.findAllByUserIdAndUsedAtIsNull(user.getId())
                    .forEach(PasswordResetToken::markUsed);
            resetTokens.flush();
            byte[] raw = new byte[32];
            secureRandom.nextBytes(raw);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
            resetTokens.saveAndFlush(new PasswordResetToken(
                    user, sha256(token), Instant.now().plus(Duration.ofMinutes(30))));
            emailService.sendPasswordReset(user.getEmail(), token);
        });
    }

    @Transactional
    public void confirmPasswordReset(String rawToken, String newPassword) {
        passwordPolicy.validate(newPassword);
        PasswordResetToken token = resetTokens.findByTokenHash(sha256(rawToken))
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REQUEST, "유효하지 않은 재설정 링크입니다."));
        if (!token.usable()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "만료되었거나 이미 사용한 재설정 링크입니다.");
        }
        token.getUser().changePassword(passwordEncoder.encode(newPassword));
        token.markUsed();
        sessions.revokeAllAfterCommit(token.getUser().getLoginId());
    }

    public User requireUser(Long id) {
        return users.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    public UserPrincipal principal(User user) {
        return new UserPrincipal(
                user.getId(),
                user.getLoginId(),
                user.getNickname(),
                user.getRole(),
                user.getStatus() == UserStatus.ACTIVE,
                !user.isTemporarilyLocked(),
                user.getSessionVersion());
    }

    private AuthDtos.UserSession session(User user, UserProfile profile) {
        return new AuthDtos.UserSession(
                user.getId(),
                user.getEmail(),
                user.getLoginId(),
                user.getNickname(),
                user.getRole(),
                user.getStatus().name(),
                profile == null ? null : profile.getRegion(),
                user.getLastLoginAt());
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
