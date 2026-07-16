package com.tinysecondhand.marketplace.notification.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.notification.dto.NotificationDtos;
import com.tinysecondhand.marketplace.notification.entity.Notification;
import com.tinysecondhand.marketplace.notification.repository.NotificationRepository;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
    private final NotificationRepository notifications;
    private final UserRepository users;
    private final JdbcTemplate jdbc;

    public NotificationService(
            NotificationRepository notifications, UserRepository users, JdbcTemplate jdbc) {
        this.notifications = notifications;
        this.users = users;
        this.jdbc = jdbc;
    }

    @Transactional
    public void send(Long userId, String type, String title, String body, String targetUrl) {
        if (!enabled(userId, type)) {
            return;
        }
        User user = users.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        notifications.save(new Notification(user, type, title, body, targetUrl));
    }

    private boolean enabled(Long userId, String type) {
        String column;
        boolean defaultValue;
        if (type.startsWith("CHAT")) {
            column = "chat_enabled";
            defaultValue = true;
        } else if (type.startsWith("FAVORITE")) {
            column = "favorite_change_enabled";
            defaultValue = true;
        } else if (type.startsWith("MARKETING")) {
            column = "marketing_enabled";
            defaultValue = false;
        } else {
            column = "trade_enabled";
            defaultValue = true;
        }
        Boolean selected = jdbc.query("select " + column + " from notification_preferences where user_id = ?",
                result -> result.next() ? result.getBoolean(1) : null, userId);
        return selected == null ? defaultValue : selected;
    }

    @Transactional(readOnly = true)
    public Page<NotificationDtos.NotificationResponse> list(Long userId, int page, int size) {
        return notifications.findAllByUserIdAndDeletedAtIsNull(
                        userId,
                        PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)),
                                Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(this::map);
    }

    @Transactional
    public void read(Long userId, Long notificationId) {
        Notification notification = notifications.findById(notificationId)
                .filter(item -> item.getUser().getId().equals(userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        notification.read();
    }

    @Transactional
    public void readAll(Long userId) {
        notifications.readAll(userId);
    }

    @Transactional
    public void delete(Long userId, Long notificationId) {
        Notification notification = notifications.findById(notificationId)
                .filter(item -> item.getUser().getId().equals(userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        notification.delete();
    }

    @Transactional(readOnly = true)
    public long unread(Long userId) {
        return notifications.countByUserIdAndReadAtIsNullAndDeletedAtIsNull(userId);
    }

    @Transactional
    public NotificationDtos.Preferences preferences(Long userId) {
        jdbc.update("""
                insert into notification_preferences (user_id)
                values (?)
                on conflict (user_id) do nothing
                """, userId);
        return jdbc.queryForObject("""
                select chat_enabled, trade_enabled, marketing_enabled, favorite_change_enabled
                from notification_preferences where user_id = ?
                """, (rs, rowNum) -> new NotificationDtos.Preferences(
                        rs.getBoolean(1), rs.getBoolean(2), rs.getBoolean(3), rs.getBoolean(4)), userId);
    }

    @Transactional
    public NotificationDtos.Preferences updatePreferences(
            Long userId, NotificationDtos.Preferences preferences) {
        jdbc.update("""
                insert into notification_preferences
                    (user_id, chat_enabled, trade_enabled, marketing_enabled, favorite_change_enabled)
                values (?, ?, ?, ?, ?)
                on conflict (user_id) do update set
                    chat_enabled = excluded.chat_enabled,
                    trade_enabled = excluded.trade_enabled,
                    marketing_enabled = excluded.marketing_enabled,
                    favorite_change_enabled = excluded.favorite_change_enabled,
                    updated_at = current_timestamp
                """,
                userId,
                preferences.chatEnabled(),
                preferences.tradeEnabled(),
                preferences.marketingEnabled(),
                preferences.favoriteChangeEnabled());
        return preferences;
    }

    private NotificationDtos.NotificationResponse map(Notification notification) {
        return new NotificationDtos.NotificationResponse(
                notification.getId(),
                notification.getNotificationType(),
                notification.getTitle(),
                notification.getBody(),
                notification.getTargetUrl(),
                notification.getReadAt() != null,
                notification.getCreatedAt());
    }
}
