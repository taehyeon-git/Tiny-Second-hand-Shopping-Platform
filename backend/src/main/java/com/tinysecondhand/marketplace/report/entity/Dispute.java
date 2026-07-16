package com.tinysecondhand.marketplace.report.entity;

import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import com.tinysecondhand.marketplace.trade.entity.TradeTransaction;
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
@Table(name = "disputes")
public class Dispute extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id")
    private TradeTransaction transaction;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "opened_by")
    private User openedBy;

    @Column(nullable = false, length = 2000)
    private String reason;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(length = 2000)
    private String resolution;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by")
    private User resolvedBy;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected Dispute() {}

    public Dispute(TradeTransaction transaction, User openedBy, String reason) {
        this.transaction = transaction;
        this.openedBy = openedBy;
        this.reason = reason;
        this.status = "OPEN";
    }

    public void resolve(User admin, String resolution) {
        this.status = "RESOLVED";
        this.resolvedBy = admin;
        this.resolution = resolution;
        this.resolvedAt = Instant.now();
    }

    public Long getId() { return id; }
    public TradeTransaction getTransaction() { return transaction; }
    public User getOpenedBy() { return openedBy; }
    public String getReason() { return reason; }
    public String getStatus() { return status; }
    public String getResolution() { return resolution; }
}
