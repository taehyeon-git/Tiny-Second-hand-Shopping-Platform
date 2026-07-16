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
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final ChatService chats;
    private final RateLimitService rateLimits;
    private final SimpMessagingTemplate messaging;

    public ChatController(
            ChatService chats, RateLimitService rateLimits, SimpMessagingTemplate messaging) {
        this.chats = chats;
        this.rateLimits = rateLimits;
        this.messaging = messaging;
    }

    @PostMapping("/rooms")
    @ResponseStatus(HttpStatus.CREATED)
    public ChatDtos.ChatRoomResponse start(@Valid @RequestBody ChatDtos.StartChatRequest request) {
        return chats.start(CurrentUser.require().id(), request.productId());
    }

    @GetMapping("/rooms")
    public List<ChatDtos.ChatRoomResponse> rooms() {
        return chats.mine(CurrentUser.require().id());
    }

    @GetMapping("/rooms/{roomId}/messages")
    public Page<ChatDtos.MessageResponse> messages(
            @PathVariable Long roomId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return chats.messages(CurrentUser.require().id(), roomId, page, size);
    }

    @PostMapping("/rooms/{roomId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public ChatDtos.MessageResponse send(
            @PathVariable Long roomId,
            @Valid @RequestBody ChatDtos.SendMessageRequest request) {
        Long userId = CurrentUser.require().id();
        rateLimits.check("chat", userId.toString(), 30, Duration.ofMinutes(1));
        ChatDtos.MessageResponse response = chats.send(userId, roomId, request.content());
        messaging.convertAndSend("/topic/chat/" + roomId, response);
        return response;
    }

    @DeleteMapping("/rooms/{roomId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@PathVariable Long roomId) {
        chats.leave(CurrentUser.require().id(), roomId);
    }

    @MessageMapping("/chat/{roomId}")
    public void websocketSend(
            @DestinationVariable Long roomId,
            ChatDtos.SendMessageRequest request,
            java.security.Principal principal) {
        if (!(principal instanceof org.springframework.security.authentication.UsernamePasswordAuthenticationToken token)
                || !(token.getPrincipal() instanceof com.tinysecondhand.marketplace.common.security.UserPrincipal user)) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication required");
        }
        rateLimits.check("chat", user.id().toString(), 30, Duration.ofMinutes(1));
        messaging.convertAndSend("/topic/chat/" + roomId, chats.send(user.id(), roomId, request.content()));
    }
}
