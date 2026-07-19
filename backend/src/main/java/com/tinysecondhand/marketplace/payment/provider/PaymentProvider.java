package com.tinysecondhand.marketplace.payment.provider;

public interface PaymentProvider {
    String name();
    default boolean requiresBrowserAuthentication() {
        return false;
    }
    PaymentResult createPayment(Long transactionId, long amount, String idempotencyKey);
    PaymentResult confirmPayment(String providerPaymentId, long amount);
    default PaymentResult confirmPayment(
            String providerPaymentId,
            String providerOrderId,
            long amount,
            String idempotencyKey) {
        return confirmPayment(providerPaymentId, amount);
    }
    PaymentResult cancelPayment(String providerPaymentId, String reason);
    PaymentResult refundPayment(String providerPaymentId, long amount, String reason);
    PaymentResult getPaymentStatus(String providerPaymentId);

    record PaymentResult(
            boolean success,
            String providerPaymentId,
            String status,
            String message,
            String providerOrderId,
            Long totalAmount) {
        public PaymentResult(
                boolean success,
                String providerPaymentId,
                String status,
                String message) {
            this(success, providerPaymentId, status, message, null, null);
        }
    }
}
