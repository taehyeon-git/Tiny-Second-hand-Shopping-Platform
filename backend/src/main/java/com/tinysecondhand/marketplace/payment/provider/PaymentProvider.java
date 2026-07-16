package com.tinysecondhand.marketplace.payment.provider;

public interface PaymentProvider {
    String name();
    PaymentResult createPayment(Long transactionId, long amount, String idempotencyKey);
    PaymentResult confirmPayment(String providerPaymentId, long amount);
    PaymentResult cancelPayment(String providerPaymentId, String reason);
    PaymentResult refundPayment(String providerPaymentId, long amount, String reason);
    PaymentResult getPaymentStatus(String providerPaymentId);

    record PaymentResult(boolean success, String providerPaymentId, String status, String message) {}
}
