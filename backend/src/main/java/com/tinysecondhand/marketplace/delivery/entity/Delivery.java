package com.tinysecondhand.marketplace.delivery.entity;

import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import com.tinysecondhand.marketplace.trade.entity.TradeTransaction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "deliveries")
public class Delivery extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", unique = true)
    private TradeTransaction transaction;

    @Column(name = "recipient_name", nullable = false, length = 100)
    private String recipientName;

    @Column(name = "phone_encrypted", nullable = false, columnDefinition = "text")
    private String phoneEncrypted;

    @Column(name = "postal_code", nullable = false, length = 20)
    private String postalCode;

    @Column(name = "address_encrypted", nullable = false, columnDefinition = "text")
    private String addressEncrypted;

    @Column(name = "detail_address_encrypted", columnDefinition = "text")
    private String detailAddressEncrypted;

    @Column(length = 80)
    private String courier;

    @Column(name = "tracking_number", length = 100)
    private String trackingNumber;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "shipped_at")
    private Instant shippedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    protected Delivery() {}

    public Delivery(
            TradeTransaction transaction,
            String recipientName,
            String phoneEncrypted,
            String postalCode,
            String addressEncrypted,
            String detailAddressEncrypted) {
        this.transaction = transaction;
        this.recipientName = recipientName;
        this.phoneEncrypted = phoneEncrypted;
        this.postalCode = postalCode;
        this.addressEncrypted = addressEncrypted;
        this.detailAddressEncrypted = detailAddressEncrypted;
        this.status = "ADDRESS_REGISTERED";
    }

    public void ship(String courier, String trackingNumber) {
        this.courier = courier;
        this.trackingNumber = trackingNumber;
        this.status = "SHIPPED";
        this.shippedAt = Instant.now();
    }

    public void changeAddress(
            String recipientName,
            String phoneEncrypted,
            String postalCode,
            String addressEncrypted,
            String detailAddressEncrypted) {
        this.recipientName = recipientName;
        this.phoneEncrypted = phoneEncrypted;
        this.postalCode = postalCode;
        this.addressEncrypted = addressEncrypted;
        this.detailAddressEncrypted = detailAddressEncrypted;
        this.status = "ADDRESS_REGISTERED";
    }

    public void delivered() {
        this.status = "DELIVERED";
        this.deliveredAt = Instant.now();
    }

    public Long getId() { return id; }
    public TradeTransaction getTransaction() { return transaction; }
    public String getRecipientName() { return recipientName; }
    public String getPhoneEncrypted() { return phoneEncrypted; }
    public String getPostalCode() { return postalCode; }
    public String getAddressEncrypted() { return addressEncrypted; }
    public String getDetailAddressEncrypted() { return detailAddressEncrypted; }
    public String getCourier() { return courier; }
    public String getTrackingNumber() { return trackingNumber; }
    public String getStatus() { return status; }
}
