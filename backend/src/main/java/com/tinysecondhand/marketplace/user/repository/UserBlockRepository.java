package com.tinysecondhand.marketplace.user.repository;

import com.tinysecondhand.marketplace.user.entity.UserBlock;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserBlockRepository extends JpaRepository<UserBlock, Long> {
    Optional<UserBlock> findByBlockerIdAndBlockedId(Long blockerId, Long blockedId);
    List<UserBlock> findAllByBlockerIdOrderByCreatedAtDesc(Long blockerId);
    boolean existsByBlockerIdAndBlockedId(Long blockerId, Long blockedId);
    boolean existsByBlockerIdAndBlockedIdOrBlockerIdAndBlockedId(
            Long blockerA, Long blockedA, Long blockerB, Long blockedB);
}
