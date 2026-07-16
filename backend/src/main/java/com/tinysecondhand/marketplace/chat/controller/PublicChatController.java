package com.tinysecondhand.marketplace.chat.controller;

import com.tinysecondhand.marketplace.chat.dto.ChatDtos;
import com.tinysecondhand.marketplace.chat.service.ChatService;
import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.common.security.RateLimitService;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.DeleteMapping;

@RestController
@RequestMapping("/api/public-chat")
public class PublicChatController {
    private final ChatService chats;
    private final RateLimitService limits;
    private final SimpMessagingTemplate messaging;

    public PublicChatController(ChatService chats, RateLimitService limits, SimpMessagingTemplate messaging) {
        this.chats = chats;
        this.limits = limits;
        this.messaging = messaging;
    }

    @GetMapping("/channels")
    public List<ChatDtos.ChannelResponse> channels() {
        return chats.channels(CurrentUser.require().id());
    }

    @GetMapping("/channels/{channelId}/messages")
    public Page<ChatDtos.MessageResponse> messages(
            @PathVariable Long channelId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return chats.publicMessages(CurrentUser.require().id(), channelId, page, size);
    }

    @PostMapping("/channels/{channelId}/members")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void join(@PathVariable Long channelId) {
        chats.joinPublic(CurrentUser.require().id(), channelId);
    }

    @DeleteMapping("/channels/{channelId}/members/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@PathVariable Long channelId) {
        chats.leavePublic(CurrentUser.require().id(), channelId);
    }

    @PostMapping("/channels/{channelId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public ChatDtos.MessageResponse send(
            @PathVariable Long channelId,
            @Valid @RequestBody ChatDtos.SendMessageRequest request) {
        Long userId = CurrentUser.require().id();
        limits.check("public-chat", userId.toString(), 15, Duration.ofMinutes(1));
        ChatDtos.MessageResponse response = chats.sendPublic(userId, channelId, request.content());
        messaging.convertAndSend("/topic/public-chat/" + channelId, response);
        return response;
    }
}
