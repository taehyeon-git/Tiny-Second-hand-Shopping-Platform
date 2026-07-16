package com.tinysecondhand.marketplace.identity.entity;

import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import com.tinysecondhand.marketplace.user.entity.User;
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
@Table(name = "identity_verifications")
public class IdentityVerification extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @Column(nullable = false, length = 30)
    private String provider;

    @Column(name = "provider_reference", nullable = false, length = 100)
    private String providerReference;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    protected IdentityVerification() {}

    public IdentityVerification(User user, String provider, String providerReference, boolean verified) {
        this.user = user;
        this.provider = provider;
        this.providerReference = providerReference;
        this.status = verified ? "VERIFIED" : "FAILED";
        this.verifiedAt = verified ? Instant.now() : null;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getProvider() { return provider; }
    public String getStatus() { return status; }
    public Instant getVerifiedAt() { return verifiedAt; }
}
