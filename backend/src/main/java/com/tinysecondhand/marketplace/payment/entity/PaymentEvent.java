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
import java.time.Instant;

@Entity
@Table(name = "payment_events")
public class PaymentEvent extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id")
    private Payment payment;

    @Column(name = "provider_event_id", nullable = false, unique = true, length = 120)
    private String providerEventId;

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Column(name = "signature_valid", nullable = false)
    private boolean signatureValid;

    @Column(name = "payload_hash", nullable = false, length = 64)
    private String payloadHash;

    @Column(name = "processed_at")
    private Instant processedAt;

    protected PaymentEvent() {}

    public PaymentEvent(
            Payment payment,
            String providerEventId,
            String eventType,
            boolean signatureValid,
            String payloadHash) {
        this.payment = payment;
        this.providerEventId = providerEventId;
        this.eventType = eventType;
        this.signatureValid = signatureValid;
        this.payloadHash = payloadHash;
    }

    public void markProcessed() {
        this.processedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Payment getPayment() { return payment; }
    public String getProviderEventId() { return providerEventId; }
    public String getEventType() { return eventType; }
    public boolean isSignatureValid() { return signatureValid; }
    public String getPayloadHash() { return payloadHash; }
    public Instant getProcessedAt() { return processedAt; }
}
