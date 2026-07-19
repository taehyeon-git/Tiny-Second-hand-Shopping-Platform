package com.tinysecondhand.marketplace.common.security;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.entity.UserRole;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AccountSecurityServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final AccountSecurityService service = new AccountSecurityService(users);

    @Test
    void rejectsSuspendedAccountEvenWhenSessionPrincipalWasActive() {
        User user = user();
        user.suspend();
        when(users.findById(1L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.requireCurrent(principal(0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> org.assertj.core.api.Assertions.assertThat(error.getErrorCode())
                                .isEqualTo(ErrorCode.ACCOUNT_SUSPENDED));
    }

    @Test
    void rejectsStaleSessionAfterSecurityVersionChanges() {
        User user = user();
        user.changePassword("new-hash");
        when(users.findById(1L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.requireCurrent(principal(0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> org.assertj.core.api.Assertions.assertThat(error.getErrorCode())
                                .isEqualTo(ErrorCode.AUTHENTICATION_REQUIRED));
    }

    private User user() {
        return new User("user@example.com", "user", "hash", "사용자", UserRole.USER);
    }

    private UserPrincipal principal(int version) {
        return new UserPrincipal(1L, "user", "사용자", UserRole.USER, true, true, version);
    }
}
