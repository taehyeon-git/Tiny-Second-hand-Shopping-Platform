package com.tinysecondhand.marketplace.common.security;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.entity.UserStatus;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountSecurityService {
    private final UserRepository users;

    public AccountSecurityService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public User requireCurrent(UserPrincipal principal) {
        User user = users.findById(principal.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.ACCOUNT_SUSPENDED);
        }
        if (user.isTemporarilyLocked()) {
            throw new BusinessException(ErrorCode.ACCOUNT_LOCKED);
        }
        if (user.getSessionVersion() != principal.sessionVersion()) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED,
                    "계정 보안 정보가 변경되어 다시 로그인해야 합니다.");
        }
        return user;
    }
}
