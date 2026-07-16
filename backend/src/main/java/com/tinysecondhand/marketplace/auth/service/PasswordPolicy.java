package com.tinysecondhand.marketplace.auth.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import org.springframework.stereotype.Component;

@Component
public class PasswordPolicy {
    public void validate(String password) {
        boolean strong = password != null
                && password.length() >= 10
                && password.length() <= 72
                && password.chars().anyMatch(Character::isUpperCase)
                && password.chars().anyMatch(Character::isLowerCase)
                && password.chars().anyMatch(Character::isDigit)
                && password.chars().anyMatch(ch -> !Character.isLetterOrDigit(ch));
        if (!strong) {
            throw new BusinessException(
                    ErrorCode.INVALID_REQUEST,
                    "비밀번호는 10자 이상이며 영문 대·소문자, 숫자, 특수문자를 포함해야 합니다.");
        }
    }
}
