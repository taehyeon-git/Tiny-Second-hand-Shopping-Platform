package com.tinysecondhand.marketplace.identity.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.identity.entity.IdentityVerification;
import com.tinysecondhand.marketplace.identity.provider.IdentityVerificationProvider;
import com.tinysecondhand.marketplace.identity.repository.IdentityVerificationRepository;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IdentityService {
    private final IdentityVerificationRepository verifications;
    private final IdentityVerificationProvider provider;
    private final UserRepository users;

    public IdentityService(
            IdentityVerificationRepository verifications,
            IdentityVerificationProvider provider,
            UserRepository users) {
        this.verifications = verifications;
        this.provider = provider;
        this.users = users;
    }

    @Transactional
    public Response verify(Long userId) {
        return verifications.findByUserId(userId).map(this::map).orElseGet(() -> {
            User user = users.findById(userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
            IdentityVerificationProvider.Result result = provider.verify(userId);
            return map(verifications.save(new IdentityVerification(
                    user, provider.name(), result.providerReference(), result.verified())));
        });
    }

    @Transactional(readOnly = true)
    public Response status(Long userId) {
        return verifications.findByUserId(userId)
                .map(this::map)
                .orElse(new Response(false, "NOT_VERIFIED", null, null));
    }

    private Response map(IdentityVerification verification) {
        return new Response(
                "VERIFIED".equals(verification.getStatus()),
                verification.getStatus(),
                verification.getProvider(),
                verification.getVerifiedAt());
    }

    public record Response(boolean verified, String status, String provider, Instant verifiedAt) {}
}
