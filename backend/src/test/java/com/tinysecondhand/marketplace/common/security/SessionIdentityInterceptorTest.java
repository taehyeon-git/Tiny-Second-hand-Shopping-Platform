package com.tinysecondhand.marketplace.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.user.entity.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class SessionIdentityInterceptorTest {
    private final SessionIdentityInterceptor interceptor = new SessionIdentityInterceptor();

    @BeforeEach
    void authenticate() {
        UserPrincipal principal = new UserPrincipal(
                2L, "seller", "hash", "판매자", UserRole.USER, true, true);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        principal, null, principal.getAuthorities()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectsMutationWhenTheBrowserViewBelongsToAnotherUser() {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "POST", "/api/transactions/10/accept");
        request.addHeader(SessionIdentityInterceptor.EXPECTED_USER_HEADER, "4");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThatThrownBy(() -> interceptor.preHandle(request, response, new Object()))
                .isInstanceOfSatisfying(BusinessException.class, exception ->
                        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.SESSION_USER_MISMATCH));
        assertThat(response.getHeader(SessionIdentityInterceptor.AUTHENTICATED_USER_HEADER))
                .isEqualTo("2");
    }

    @Test
    void allowsMutationWhenExpectedAndAuthenticatedUsersMatch() {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "POST", "/api/chat/rooms/1/messages");
        request.addHeader(SessionIdentityInterceptor.EXPECTED_USER_HEADER, "2");

        assertThat(interceptor.preHandle(request, new MockHttpServletResponse(), new Object())).isTrue();
    }

    @Test
    void allowsLoginToReplaceAnExistingSessionIntentionally() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
        request.addHeader(SessionIdentityInterceptor.EXPECTED_USER_HEADER, "4");

        assertThat(interceptor.preHandle(request, new MockHttpServletResponse(), new Object())).isTrue();
    }
}
