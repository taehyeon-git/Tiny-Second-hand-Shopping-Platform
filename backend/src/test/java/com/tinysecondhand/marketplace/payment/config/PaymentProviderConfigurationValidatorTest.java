package com.tinysecondhand.marketplace.payment.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PaymentProviderConfigurationValidatorTest {
    @Test
    void acceptsMockWithoutTossKeys() {
        TossPaymentProperties properties = new TossPaymentProperties();
        assertThatCode(() -> new PaymentProviderConfigurationValidator("mock", properties).validate())
                .doesNotThrowAnyException();
    }

    @Test
    void acceptsOnlyTestKeysForTossTestMode() {
        TossPaymentProperties properties = new TossPaymentProperties();
        properties.setClientKey("test_ck_valid-client");
        properties.setSecretKey("test_sk_valid-secret");
        assertThatCode(() -> new PaymentProviderConfigurationValidator("toss-test", properties).validate())
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsUnknownProviderAndLiveKeys() {
        assertThatThrownBy(() -> new PaymentProviderConfigurationValidator(
                "unknown", new TossPaymentProperties()).validate())
                .isInstanceOf(IllegalStateException.class);

        TossPaymentProperties properties = new TossPaymentProperties();
        properties.setClientKey("live_ck_forbidden");
        properties.setSecretKey("live_sk_forbidden");
        assertThatThrownBy(() -> new PaymentProviderConfigurationValidator("mock", properties).validate())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("live key");
    }
}
