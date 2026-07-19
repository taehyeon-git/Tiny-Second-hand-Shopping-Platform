package com.tinysecondhand.marketplace.chat.config;

import com.tinysecondhand.marketplace.chat.service.ChatService;
import com.tinysecondhand.marketplace.common.security.AccountSecurityService;
import com.tinysecondhand.marketplace.common.security.UserPrincipal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class StompAuthorizationInterceptor implements ChannelInterceptor {
    private static final Pattern PRIVATE_SUBSCRIPTION = Pattern.compile("^/topic/chat/(\\d+)$");
    private static final Pattern PUBLIC_SUBSCRIPTION = Pattern.compile("^/topic/public-chat/(\\d+)$");
    private static final Pattern PRIVATE_SEND = Pattern.compile("^/app/chat/(\\d+)$");

    private final ChatService chats;
    private final AccountSecurityService accounts;

    public StompAuthorizationInterceptor(ChatService chats, AccountSecurityService accounts) {
        this.chats = chats;
        this.accounts = accounts;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(message);
        StompCommand command = accessor.getCommand();
        if (command != StompCommand.CONNECT
                && command != StompCommand.SUBSCRIBE
                && command != StompCommand.SEND) {
            return message;
        }

        UserPrincipal principal = requirePrincipal(accessor);
        try {
            accounts.requireCurrent(principal);
            if (command == StompCommand.SUBSCRIBE) {
                authorizeSubscription(principal.id(), accessor.getDestination());
            } else if (command == StompCommand.SEND) {
                authorizeSend(principal.id(), accessor.getDestination());
            }
            return message;
        } catch (RuntimeException exception) {
            throw new AccessDeniedException("STOMP destination is not authorized");
        }
    }

    private UserPrincipal requirePrincipal(StompHeaderAccessor accessor) {
        if (!(accessor.getUser() instanceof Authentication authentication)
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new AccessDeniedException("WebSocket authentication required");
        }
        return principal;
    }

    private void authorizeSubscription(Long userId, String destination) {
        Matcher privateMatcher = match(PRIVATE_SUBSCRIPTION, destination);
        if (privateMatcher != null) {
            chats.authorizePrivateDestination(userId, id(privateMatcher));
            return;
        }
        Matcher publicMatcher = match(PUBLIC_SUBSCRIPTION, destination);
        if (publicMatcher != null) {
            chats.authorizePublicDestination(userId, id(publicMatcher));
            return;
        }
        throw new AccessDeniedException("Unsupported STOMP subscription destination");
    }

    private void authorizeSend(Long userId, String destination) {
        Matcher matcher = match(PRIVATE_SEND, destination);
        if (matcher == null) {
            throw new AccessDeniedException("Unsupported STOMP send destination");
        }
        chats.authorizePrivateDestination(userId, id(matcher));
    }

    private Matcher match(Pattern pattern, String destination) {
        if (destination == null) {
            return null;
        }
        Matcher matcher = pattern.matcher(destination);
        return matcher.matches() ? matcher : null;
    }

    private Long id(Matcher matcher) {
        try {
            return Long.valueOf(matcher.group(1));
        } catch (NumberFormatException exception) {
            throw new AccessDeniedException("Invalid STOMP destination");
        }
    }
}
