package com.tinysecondhand.marketplace.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class ChatDtos {
    private ChatDtos() {}

    public record StartChatRequest(Long productId) {}

    public record SendMessageRequest(
            @NotBlank @Size(max = 2000) String content) {}

    public record ChatRoomResponse(
            Long id,
            Long productId,
            String productTitle,
            String productThumbnail,
            Long otherUserId,
            String otherNickname,
            Instant lastMessageAt,
            long unreadCount) {}

    public record MessageResponse(
            Long id,
            Long roomId,
            Long senderId,
            String senderNickname,
            String type,
            String content,
            Instant createdAt) {}

    public record ChannelResponse(
            Long id, String type, String referenceKey, String name, boolean locked, boolean member) {}
}
