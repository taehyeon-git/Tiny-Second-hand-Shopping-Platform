package com.tinysecondhand.marketplace.identity.repository;

import com.tinysecondhand.marketplace.identity.entity.IdentityVerification;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdentityVerificationRepository extends JpaRepository<IdentityVerification, Long> {
    Optional<IdentityVerification> findByUserId(Long userId);
}
