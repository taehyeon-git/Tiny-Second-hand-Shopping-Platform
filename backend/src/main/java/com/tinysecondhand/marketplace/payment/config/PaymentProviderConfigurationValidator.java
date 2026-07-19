package com.tinysecondhand.marketplace.payment.config;

import jakarta.annotation.PostConstruct;
import java.net.URI;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PaymentProviderConfigurationValidator {
    private static final Set<String> ALLOWED_PROVIDERS = Set.of("mock", "toss-test");

    private final String provider;
    private final TossPaymentProperties toss;

    public PaymentProviderConfigurationValidator(
            @Value("${app.payment.provider:mock}") String provider,
            TossPaymentProperties toss) {
        this.provider = normalize(provider);
        this.toss = toss;
    }

    @PostConstruct
    void validate() {
        if (!ALLOWED_PROVIDERS.contains(provider)) {
            throw new IllegalStateException(
                    "Unsupported payment provider. APP_PAYMENT_PROVIDER must be mock or toss-test.");
        }
        rejectLiveKey("TOSS_CLIENT_KEY", toss.getClientKey());
        rejectLiveKey("TOSS_SECRET_KEY", toss.getSecretKey());
        if (!provider.equals("toss-test")) {
            return;
        }
        if (!toss.getClientKey().startsWith("test_ck_")) {
            throw new IllegalStateException("TOSS_CLIENT_KEY must be a Toss Payments test client key.");
        }
        if (!toss.getSecretKey().startsWith("test_sk_")) {
            throw new IllegalStateException("TOSS_SECRET_KEY must be a Toss Payments test secret key.");
        }
        URI apiBase = URI.create(toss.getApiBaseUrl());
        if ((!"https".equalsIgnoreCase(apiBase.getScheme())
                || !"api.tosspayments.com".equalsIgnoreCase(apiBase.getHost()))
                && !toss.isAllowTestStubEndpoint()) {
            throw new IllegalStateException("The Toss API endpoint must be https://api.tosspayments.com.");
        }
        if (toss.getMaxResponseBytes() < 1024 || toss.getMaxResponseBytes() > 5_242_880) {
            throw new IllegalStateException("Toss API response limit must be between 1 KiB and 5 MiB.");
        }
    }

    private void rejectLiveKey(String name, String value) {
        if (normalize(value).startsWith("live_")) {
            throw new IllegalStateException(name + " must never contain a live key in this application.");
        }
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
