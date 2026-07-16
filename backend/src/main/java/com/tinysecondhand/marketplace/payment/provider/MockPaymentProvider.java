package com.tinysecondhand.marketplace.payment.provider;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "mock", matchIfMissing = true)
public class MockPaymentProvider implements PaymentProvider {
    private final Map<String, String> statuses = new ConcurrentHashMap<>();

    @Override
    public String name() {
        return "MOCK";
    }

    @Override
    public PaymentResult createPayment(Long transactionId, long amount, String idempotencyKey) {
        String id = "mock_" + UUID.randomUUID();
        statuses.put(id, "READY");
        return new PaymentResult(true, id, "READY", null);
    }

    @Override
    public PaymentResult confirmPayment(String providerPaymentId, long amount) {
        statuses.put(providerPaymentId, "PAID");
        return new PaymentResult(true, providerPaymentId, "PAID", null);
    }

    @Override
    public PaymentResult cancelPayment(String providerPaymentId, String reason) {
        statuses.put(providerPaymentId, "CANCELLED");
        return new PaymentResult(true, providerPaymentId, "CANCELLED", null);
    }

    @Override
    public PaymentResult refundPayment(String providerPaymentId, long amount, String reason) {
        statuses.put(providerPaymentId, "REFUNDED");
        return new PaymentResult(true, providerPaymentId, "REFUNDED", null);
    }

    @Override
    public PaymentResult getPaymentStatus(String providerPaymentId) {
        String status = statuses.getOrDefault(providerPaymentId, "UNKNOWN");
        return new PaymentResult(!"UNKNOWN".equals(status), providerPaymentId, status, null);
    }
}
