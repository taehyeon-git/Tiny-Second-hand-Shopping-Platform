package com.tinysecondhand.marketplace.common.config;

import jakarta.annotation.PostConstruct;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("prod")
public class ProductionSafetyValidator {
    private static final String DEFAULT_ENCRYPTION_KEY =
            "local-development-encryption-key-change-me";
    private static final String DEFAULT_WEBHOOK_SECRET =
            "local-payment-webhook-secret-change-me";

    private final String paymentProvider;
    private final String identityProvider;
    private final String mailProvider;
    private final String encryptionKey;
    private final String webhookSecret;
    private final boolean seedEnabled;

    public ProductionSafetyValidator(
            @Value("${app.payment.provider}") String paymentProvider,
            @Value("${app.identity.provider}") String identityProvider,
            @Value("${app.mail.provider}") String mailProvider,
            @Value("${app.encryption-key}") String encryptionKey,
            @Value("${app.payment.webhook-secret}") String webhookSecret,
            @Value("${app.seed.enabled:false}") boolean seedEnabled) {
        this.paymentProvider = paymentProvider;
        this.identityProvider = identityProvider;
        this.mailProvider = mailProvider;
        this.encryptionKey = encryptionKey;
        this.webhookSecret = webhookSecret;
        this.seedEnabled = seedEnabled;
    }

    @PostConstruct
    void validate() {
        String normalizedPayment = normalize(paymentProvider);
        if (normalizedPayment.equals("mock") || normalizedPayment.equals("toss-test")) {
            throw unsafe("운영 환경에서는 Mock/Toss TEST 결제 Provider를 사용할 수 없습니다.");
        }
        requireNonDevelopmentProvider("identity", identityProvider, "mock");
        String normalizedMail = normalize(mailProvider);
        if (normalizedMail.equals("mock") || normalizedMail.equals("console")) {
            throw unsafe("운영 환경에서는 Console/Mock 메일 Provider를 사용할 수 없습니다.");
        }
        requireSecret("APP_ENCRYPTION_KEY", encryptionKey, DEFAULT_ENCRYPTION_KEY);
        requireSecret("APP_PAYMENT_WEBHOOK_SECRET", webhookSecret, DEFAULT_WEBHOOK_SECRET);
        if (seedEnabled) {
            throw unsafe("운영 환경에서는 개발 시드를 활성화할 수 없습니다.");
        }
    }

    private void requireNonDevelopmentProvider(String name, String value, String rejected) {
        if (normalize(value).equals(rejected)) {
            throw unsafe("운영 환경에서는 " + name + " Provider로 " + rejected + "를 사용할 수 없습니다.");
        }
    }

    private void requireSecret(String name, String value, String rejectedDefault) {
        if (value == null || value.length() < 32 || value.equals(rejectedDefault)) {
            throw unsafe(name + "는 기본값이 아닌 32자 이상의 비밀값이어야 합니다.");
        }
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private IllegalStateException unsafe(String message) {
        return new IllegalStateException("Unsafe production configuration: " + message);
    }
}
