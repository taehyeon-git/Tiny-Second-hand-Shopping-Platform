package com.tinysecondhand.marketplace.payment.entity;

import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import com.tinysecondhand.marketplace.trade.entity.TradeTransaction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "payments")
public class Payment extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id")
    private TradeTransaction transaction;

    @Column(nullable = false, length = 30)
    private String provider;

    @Column(name = "provider_payment_id", length = 200)
    private String providerPaymentId;

    @Column(name = "provider_order_id", unique = true, length = 64)
    private String providerOrderId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 100)
    private String idempotencyKey;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = 3)
    private String currency = "KRW";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentStatus status;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    protected Payment() {}

    public Payment(TradeTransaction transaction, String provider, String idempotencyKey, long amount) {
        this(transaction, provider, idempotencyKey, amount, null, "KRW", null);
    }

    public Payment(
            TradeTransaction transaction,
            String provider,
            String idempotencyKey,
            long amount,
            String providerOrderId,
            String currency,
            Instant expiresAt) {
        this.transaction = transaction;
        this.provider = provider;
        this.idempotencyKey = idempotencyKey;
        this.amount = amount;
        this.providerOrderId = providerOrderId;
        this.currency = currency;
        this.expiresAt = expiresAt;
        this.status = PaymentStatus.READY;
    }

    public void markPaid(String providerPaymentId) {
        this.providerPaymentId = providerPaymentId;
        this.status = PaymentStatus.PAID;
        this.paidAt = Instant.now();
    }

    public void markInProgress(String providerPaymentId) {
        if (status != PaymentStatus.READY) {
            throw new IllegalStateException("Only a ready payment can be started");
        }
        this.providerPaymentId = providerPaymentId;
        this.status = PaymentStatus.IN_PROGRESS;
    }

    public void markFailed(String reason) {
        status = PaymentStatus.FAILED;
        failureReason = reason;
    }

    public void markRefunded() {
        status = PaymentStatus.REFUNDED;
    }

    public void markCancelled() {
        status = PaymentStatus.CANCELLED;
    }

    public Long getId() { return id; }
    public TradeTransaction getTransaction() { return transaction; }
    public String getProvider() { return provider; }
    public String getProviderPaymentId() { return providerPaymentId; }
    public String getProviderOrderId() { return providerOrderId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public long getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public PaymentStatus getStatus() { return status; }
    public String getFailureReason() { return failureReason; }
    public Instant getPaidAt() { return paidAt; }
    public Instant getExpiresAt() { return expiresAt; }
}
