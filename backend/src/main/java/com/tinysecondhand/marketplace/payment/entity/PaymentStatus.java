package com.tinysecondhand.marketplace.payment.entity;

public enum PaymentStatus {
    READY,
    IN_PROGRESS,
    PAID,
    FAILED,
    CANCELLED,
    PARTIALLY_REFUNDED,
    REFUNDED
}
