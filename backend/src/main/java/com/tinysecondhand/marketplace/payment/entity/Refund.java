package com.tinysecondhand.marketplace.payment.entity;

import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "refunds")
public class Refund extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id")
    private Payment payment;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "provider_refund_id", length = 120)
    private String providerRefundId;

    protected Refund() {}

    public Refund(Payment payment, long amount, String reason) {
        this.payment = payment;
        this.amount = amount;
        this.reason = reason;
        this.status = "REQUESTED";
    }

    public void markCompleted(String providerRefundId) {
        this.providerRefundId = providerRefundId;
        this.status = "COMPLETED";
    }

    public Long getId() { return id; }
    public Payment getPayment() { return payment; }
    public long getAmount() { return amount; }
    public String getStatus() { return status; }
    public String getReason() { return reason; }
    public String getProviderRefundId() { return providerRefundId; }
}
