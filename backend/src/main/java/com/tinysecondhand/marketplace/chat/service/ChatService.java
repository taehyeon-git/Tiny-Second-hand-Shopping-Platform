package com.tinysecondhand.marketplace.chat.service;

import com.tinysecondhand.marketplace.chat.dto.ChatDtos;
import com.tinysecondhand.marketplace.chat.entity.ChatMessage;
import com.tinysecondhand.marketplace.chat.entity.ChatRoom;
import com.tinysecondhand.marketplace.chat.entity.PublicChatChannel;
import com.tinysecondhand.marketplace.chat.entity.PublicChatMessage;
import com.tinysecondhand.marketplace.chat.repository.ChatMessageRepository;
import com.tinysecondhand.marketplace.chat.repository.ChatRoomRepository;
import com.tinysecondhand.marketplace.chat.repository.PublicChatChannelRepository;
import com.tinysecondhand.marketplace.chat.repository.PublicChatMessageRepository;
import com.tinysecondhand.marketplace.admin.repository.ProhibitedKeywordRepository;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.notification.service.NotificationService;
import com.tinysecondhand.marketplace.product.entity.Product;
import com.tinysecondhand.marketplace.product.entity.ProductImage;
import com.tinysecondhand.marketplace.product.repository.ProductImageRepository;
import com.tinysecondhand.marketplace.product.repository.ProductRepository;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import com.tinysecondhand.marketplace.user.repository.UserProfileRepository;
import com.tinysecondhand.marketplace.user.service.UserService;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatService {
    private final ChatRoomRepository rooms;
    private final ChatMessageRepository messages;
    private final PublicChatChannelRepository channels;
    private final PublicChatMessageRepository publicMessages;
    private final ProductRepository products;
    private final ProductImageRepository images;
    private final UserRepository users;
    private final UserService userService;
    private final JdbcTemplate jdbc;
    private final NotificationService notifications;
    private final boolean publicChatEnabled;
    private final UserProfileRepository profiles;
    private final ProhibitedKeywordRepository prohibitedKeywords;

    public ChatService(
            ChatRoomRepository rooms,
            ChatMessageRepository messages,
            PublicChatChannelRepository channels,
            PublicChatMessageRepository publicMessages,
            ProductRepository products,
            ProductImageRepository images,
            UserRepository users,
            UserService userService,
            JdbcTemplate jdbc,
            NotificationService notifications,
            UserProfileRepository profiles,
            ProhibitedKeywordRepository prohibitedKeywords,
            @Value("${app.public-chat-enabled:true}") boolean publicChatEnabled) {
        this.rooms = rooms;
        this.messages = messages;
        this.channels = channels;
        this.publicMessages = publicMessages;
        this.products = products;
        this.images = images;
        this.users = users;
        this.userService = userService;
        this.jdbc = jdbc;
        this.notifications = notifications;
        this.profiles = profiles;
        this.prohibitedKeywords = prohibitedKeywords;
        this.publicChatEnabled = publicChatEnabled;
    }

    @Transactional
    public ChatDtos.ChatRoomResponse start(Long buyerId, Long productId) {
        Product product = products.findById(productId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        User buyer = requireUser(buyerId);
        User seller = product.getSeller();
        if (seller.getId().equals(buyerId)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "자신에게 채팅을 시작할 수 없습니다.");
        }
        if (userService.isBlockedEitherWay(buyerId, seller.getId())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        ChatRoom room = rooms.findByProductIdAndBuyerIdAndSellerId(productId, buyerId, seller.getId())
                .orElseGet(() -> {
                    ChatRoom created = rooms.saveAndFlush(new ChatRoom(product, buyer, seller));
                    jdbc.update("""
                            insert into chat_room_members (chat_room_id, user_id)
                            values (?, ?), (?, ?)
                            on conflict (chat_room_id, user_id) do nothing
                            """, created.getId(), buyerId, created.getId(), seller.getId());
                    messages.save(new ChatMessage(created, null, "채팅이 시작되었습니다.", "SYSTEM"));
                    return created;
                });
        jdbc.update("""
                update chat_room_members set left_at = null, updated_at = current_timestamp
                where chat_room_id = ? and user_id in (?, ?)
                """, room.getId(), buyerId, seller.getId());
        return room(room, buyerId);
    }

    @Transactional(readOnly = true)
    public List<ChatDtos.ChatRoomResponse> mine(Long userId) {
        return rooms.findMine(userId).stream()
                .filter(room -> isRoomMember(room.getId(), userId))
                .map(room -> room(room, userId))
                .toList();
    }

    @Transactional
    public Page<ChatDtos.MessageResponse> messages(Long userId, Long roomId, int page, int size) {
        ChatRoom room = requireMember(roomId, userId);
        Page<ChatDtos.MessageResponse> result = messages.findAllByRoomId(
                        room.getId(),
                        PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)),
                                Sort.by(Sort.Direction.DESC, "id")))
                .map(this::message);
        messages.findTopByRoomIdOrderByIdDesc(roomId).ifPresent(last -> jdbc.update("""
                update chat_room_members
                set last_read_message_id = ?, updated_at = current_timestamp
                where chat_room_id = ? and user_id = ? and left_at is null
                """, last.getId(), roomId, userId));
        return result;
    }

    @Transactional
    public ChatDtos.MessageResponse send(Long userId, Long roomId, String content) {
        ChatRoom room = requireMember(roomId, userId);
        if (!room.isActive()) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        Long other = room.getBuyer().getId().equals(userId)
                ? room.getSeller().getId() : room.getBuyer().getId();
        if (userService.isBlockedEitherWay(userId, other)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        User sender = requireUser(userId);
        ChatMessage saved = messages.save(new ChatMessage(room, sender, sanitize(content, 2000), "TEXT"));
        room.touch();
        notifications.send(
                other,
                "CHAT_MESSAGE",
                sender.getNickname() + "님의 새 메시지",
                saved.getContent().length() > 80 ? saved.getContent().substring(0, 80) + "…" : saved.getContent(),
                "/chat/" + roomId);
        return message(saved);
    }

    @Transactional(readOnly = true)
    public void authorizePrivateDestination(Long userId, Long roomId) {
        ChatRoom room = requireMember(roomId, userId);
        if (!room.isActive()) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        Long other = room.getBuyer().getId().equals(userId)
                ? room.getSeller().getId() : room.getBuyer().getId();
        if (userService.isBlockedEitherWay(userId, other)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
    }

    @Transactional(readOnly = true)
    public void authorizePublicDestination(Long userId, Long channelId) {
        requirePublicEnabled();
        PublicChatChannel channel = requireChannel(channelId);
        requirePublicMember(channelId, userId);
        requireChannelPolicy(channel, userId);
    }

    @Transactional(readOnly = true)
    public List<ChatDtos.ChannelResponse> channels(Long userId) {
        requirePublicEnabled();
        return channels.findAll(Sort.by("id")).stream()
                .map(channel -> new ChatDtos.ChannelResponse(
                        channel.getId(), channel.getChannelType(), channel.getReferenceKey(),
                        channel.getName(), channel.isLocked(), isPublicMember(channel.getId(), userId)))
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<ChatDtos.MessageResponse> publicMessages(Long userId, Long channelId, int page, int size) {
        requirePublicEnabled();
        PublicChatChannel channel = requireChannel(channelId);
        requirePublicMember(channelId, userId);
        requireChannelPolicy(channel, userId);
        return publicMessages.findAllByChannelId(
                        channelId,
                        PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)),
                                Sort.by(Sort.Direction.DESC, "id")))
                .map(message -> new ChatDtos.MessageResponse(
                        message.getId(),
                        channelId,
                        message.getSender() == null ? null : message.getSender().getId(),
                        message.getSender() == null ? "운영자" : message.getSender().getNickname(),
                        "TEXT",
                        message.getContent(),
                        message.getCreatedAt()));
    }

    @Transactional
    public ChatDtos.MessageResponse sendPublic(Long userId, Long channelId, String content) {
        requirePublicEnabled();
        PublicChatChannel channel = requireChannel(channelId);
        requirePublicMember(channelId, userId);
        requireChannelPolicy(channel, userId);
        if (channel.isLocked()) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "현재 잠긴 채널입니다.");
        }
        String clean = sanitize(content, 1000)
                .replaceAll("(?i)(https?://|kakao|telegram|오픈채팅)", "[외부 연락처 차단]");
        for (var keyword : prohibitedKeywords.findAllByEnabledTrue()) {
            clean = clean.replaceAll(
                    "(?iu)" + Pattern.quote(keyword.getKeyword()), "[금지어]");
        }
        User sender = requireUser(userId);
        PublicChatMessage saved = publicMessages.save(new PublicChatMessage(channel, sender, clean));
        return new ChatDtos.MessageResponse(
                saved.getId(), channelId, userId, sender.getNickname(), "TEXT", saved.getContent(), saved.getCreatedAt());
    }

    @Transactional
    public void leave(Long userId, Long roomId) {
        ChatRoom room = requireMember(roomId, userId);
        jdbc.update(
                "update chat_room_members set left_at = current_timestamp, updated_at = current_timestamp where chat_room_id = ? and user_id = ?",
                roomId, userId);
    }

    @Transactional
    public void joinPublic(Long userId, Long channelId) {
        requirePublicEnabled();
        PublicChatChannel channel = requireChannel(channelId);
        requireUser(userId);
        requireChannelPolicy(channel, userId);
        jdbc.update("""
                insert into public_chat_members (channel_id, user_id)
                values (?, ?)
                on conflict (channel_id, user_id)
                do update set left_at = null, updated_at = current_timestamp
                """, channelId, userId);
    }

    @Transactional
    public void leavePublic(Long userId, Long channelId) {
        requirePublicEnabled();
        requireChannel(channelId);
        jdbc.update("""
                update public_chat_members
                set left_at = current_timestamp, updated_at = current_timestamp
                where channel_id = ? and user_id = ?
                """, channelId, userId);
    }

    private ChatRoom requireMember(Long roomId, Long userId) {
        ChatRoom room = rooms.findById(roomId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!room.isMember(userId) || !isRoomMember(roomId, userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return room;
    }

    private boolean isRoomMember(Long roomId, Long userId) {
        Boolean member = jdbc.queryForObject("""
                select exists(select 1 from chat_room_members
                where chat_room_id = ? and user_id = ? and left_at is null)
                """, Boolean.class, roomId, userId);
        return Boolean.TRUE.equals(member);
    }

    private boolean isPublicMember(Long channelId, Long userId) {
        Boolean member = jdbc.queryForObject("""
                select exists(select 1 from public_chat_members
                where channel_id = ? and user_id = ? and left_at is null)
                """, Boolean.class, channelId, userId);
        return Boolean.TRUE.equals(member);
    }

    private void requirePublicMember(Long channelId, Long userId) {
        if (!isPublicMember(channelId, userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "채널에 먼저 참여해 주세요.");
        }
    }

    private PublicChatChannel requireChannel(Long id) {
        return channels.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private void requireChannelPolicy(PublicChatChannel channel, Long userId) {
        if (!"REGION".equals(channel.getChannelType())) {
            return;
        }
        String region = profiles.findById(userId)
                .map(profile -> profile.getRegion())
                .orElse(null);
        if (region == null || !region.strip().equalsIgnoreCase(channel.getName().strip())) {
            throw new BusinessException(
                    ErrorCode.ACCESS_DENIED,
                    "현재 프로필의 활동 지역과 일치하는 지역 채널만 이용할 수 있습니다.");
        }
    }

    private User requireUser(Long id) {
        return users.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private void requirePublicEnabled() {
        if (!publicChatEnabled) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
    }

    private String sanitize(String content, int maxLength) {
        if (content == null || content.isBlank() || content.length() > maxLength) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        return content.strip().replace("\u0000", "");
    }

    private ChatDtos.ChatRoomResponse room(ChatRoom room, Long viewerId) {
        User other = room.getBuyer().getId().equals(viewerId) ? room.getSeller() : room.getBuyer();
        String thumbnail = images.findAllByProductIdOrderBySortOrderAsc(room.getProduct().getId()).stream()
                .filter(ProductImage::isPrimary)
                .findFirst()
                .map(image -> image.getThumbnailUrl() == null ? image.getImageUrl() : image.getThumbnailUrl())
                .orElse(null);
        Long lastRead = jdbc.queryForObject("""
                select coalesce(last_read_message_id, 0) from chat_room_members
                where chat_room_id = ? and user_id = ? and left_at is null
                """, Long.class, room.getId(), viewerId);
        long unread = messages.countByRoomIdAndSenderIdNotAndIdGreaterThan(
                room.getId(), viewerId, lastRead == null ? 0L : lastRead);
        return new ChatDtos.ChatRoomResponse(
                room.getId(),
                room.getProduct().getId(),
                room.getProduct().getTitle(),
                thumbnail,
                other.getId(),
                other.getNickname(),
                room.getLastMessageAt(),
                unread);
    }

    private ChatDtos.MessageResponse message(ChatMessage message) {
        return new ChatDtos.MessageResponse(
                message.getId(),
                message.getRoom().getId(),
                message.getSender() == null ? null : message.getSender().getId(),
                message.getSender() == null ? "시스템" : message.getSender().getNickname(),
                message.getMessageType(),
                message.getContent(),
                message.getCreatedAt());
    }
}
