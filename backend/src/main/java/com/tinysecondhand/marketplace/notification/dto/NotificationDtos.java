package com.tinysecondhand.marketplace.notification.dto;

import java.time.Instant;

public final class NotificationDtos {
    private NotificationDtos() {}

    public record NotificationResponse(
            Long id,
            String type,
            String title,
            String body,
            String targetUrl,
            boolean read,
            Instant createdAt) {}

    public record UnreadCount(long count) {}

    public record Preferences(
            boolean chatEnabled,
            boolean tradeEnabled,
            boolean marketingEnabled,
            boolean favoriteChangeEnabled) {}
}
