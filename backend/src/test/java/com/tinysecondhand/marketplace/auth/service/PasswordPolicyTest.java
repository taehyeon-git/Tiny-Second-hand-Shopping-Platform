package com.tinysecondhand.marketplace.auth.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {
    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void acceptsStrongPassword() {
        assertThatCode(() -> policy.validate("Strong1234!")).doesNotThrowAnyException();
    }

    @Test
    void rejectsMissingComplexityOrShortPassword() {
        assertThatThrownBy(() -> policy.validate("password"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> policy.validate("ONLYUPPER123!"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> policy.validate("NoNumbers!!"))
                .isInstanceOf(BusinessException.class);
    }
}
