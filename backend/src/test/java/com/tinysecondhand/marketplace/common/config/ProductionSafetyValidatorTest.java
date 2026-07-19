package com.tinysecondhand.marketplace.common.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ProductionSafetyValidatorTest {
    @Test
    void rejectsDevelopmentProvidersAndDefaultSecrets() {
        ProductionSafetyValidator validator = new ProductionSafetyValidator(
                "mock",
                "mock",
                "console",
                "local-development-encryption-key-change-me",
                "local-payment-webhook-secret-change-me",
                true);

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Unsafe production configuration");
    }

    @Test
    void acceptsExplicitProductionConfiguration() {
        ProductionSafetyValidator validator = new ProductionSafetyValidator(
                "contracted-pg",
                "contracted-identity",
                "smtp",
                "0123456789abcdef0123456789abcdef",
                "abcdef0123456789abcdef0123456789",
                false);

        assertThatCode(validator::validate).doesNotThrowAnyException();
    }

    @Test
    void rejectsTossTestProviderInProduction() {
        ProductionSafetyValidator validator = new ProductionSafetyValidator(
                "toss-test",
                "contracted-identity",
                "smtp",
                "0123456789abcdef0123456789abcdef",
                "abcdef0123456789abcdef0123456789",
                false);

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Toss TEST");
    }
}
