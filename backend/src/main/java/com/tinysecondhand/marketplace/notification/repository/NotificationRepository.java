package com.tinysecondhand.marketplace.notification.repository;

import com.tinysecondhand.marketplace.notification.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    Page<Notification> findAllByUserIdAndDeletedAtIsNull(Long userId, Pageable pageable);
    long countByUserIdAndReadAtIsNullAndDeletedAtIsNull(Long userId);

    @Modifying
    @Query("update Notification n set n.readAt = current_timestamp where n.user.id = :userId and n.readAt is null")
    int readAll(@Param("userId") Long userId);
}
