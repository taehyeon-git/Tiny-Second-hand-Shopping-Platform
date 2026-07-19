package com.tinysecondhand.marketplace.chat.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.tinysecondhand.marketplace.chat.service.ChatService;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.common.security.AccountSecurityService;
import com.tinysecondhand.marketplace.common.security.UserPrincipal;
import com.tinysecondhand.marketplace.user.entity.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

class StompAuthorizationInterceptorTest {
    private final ChatService chats = mock(ChatService.class);
    private final AccountSecurityService accounts = mock(AccountSecurityService.class);
    private final MessageChannel channel = mock(MessageChannel.class);
    private final StompAuthorizationInterceptor interceptor =
            new StompAuthorizationInterceptor(chats, accounts);
    private final UserPrincipal principal =
            new UserPrincipal(7L, "buyer", "구매자", UserRole.USER, true, true, 0);

    @Test
    void authorizesPrivateSubscriptionWithAuthenticatedPrincipal() {
        interceptor.preSend(message(StompCommand.SUBSCRIBE, "/topic/chat/42", true), channel);

        verify(accounts).requireCurrent(principal);
        verify(chats).authorizePrivateDestination(7L, 42L);
    }

    @Test
    void rejectsThirdPartyPrivateSubscriptionWithoutLeakingReason() {
        doThrow(new BusinessException(ErrorCode.ACCESS_DENIED))
                .when(chats).authorizePrivateDestination(7L, 42L);

        assertThatThrownBy(() -> interceptor.preSend(
                message(StompCommand.SUBSCRIBE, "/topic/chat/42", true), channel))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("STOMP destination is not authorized");
    }

    @Test
    void rejectsUnknownOrMalformedSubscriptionDestination() {
        assertThatThrownBy(() -> interceptor.preSend(
                message(StompCommand.SUBSCRIBE, "/topic/chat/not-a-number", true), channel))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> interceptor.preSend(
                message(StompCommand.SUBSCRIBE, "/topic/other/1", true), channel))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void rejectsAnonymousConnect() {
        assertThatThrownBy(() -> interceptor.preSend(
                message(StompCommand.CONNECT, null, false), channel))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("WebSocket authentication required");
    }

    @Test
    void authorizesOnlyKnownSendDestination() {
        interceptor.preSend(message(StompCommand.SEND, "/app/chat/9", true), channel);
        verify(chats).authorizePrivateDestination(7L, 9L);

        assertThatThrownBy(() -> interceptor.preSend(
                message(StompCommand.SEND, "/app/public-chat/9", true), channel))
                .isInstanceOf(AccessDeniedException.class);
    }

    private Message<byte[]> message(StompCommand command, String destination, boolean authenticated) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setLeaveMutable(true);
        if (destination != null) {
            accessor.setDestination(destination);
        }
        if (authenticated) {
            accessor.setUser(UsernamePasswordAuthenticationToken.authenticated(
                    principal, null, principal.getAuthorities()));
        }
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
