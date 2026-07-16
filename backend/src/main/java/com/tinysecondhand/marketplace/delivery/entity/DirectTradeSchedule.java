package com.tinysecondhand.marketplace.delivery.entity;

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
@Table(name = "direct_trade_schedules")
public class DirectTradeSchedule extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id")
    private TradeTransaction transaction;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "proposer_id")
    private User proposer;

    @Column(name = "location_encrypted", nullable = false, columnDefinition = "text")
    private String locationEncrypted;

    @Column(name = "meeting_at", nullable = false)
    private Instant meetingAt;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    protected DirectTradeSchedule() {}

    public DirectTradeSchedule(
            TradeTransaction transaction, User proposer, String locationEncrypted, Instant meetingAt) {
        this.transaction = transaction;
        this.proposer = proposer;
        this.locationEncrypted = locationEncrypted;
        this.meetingAt = meetingAt;
        this.status = "PROPOSED";
    }

    public void accept() {
        status = "ACCEPTED";
        acceptedAt = Instant.now();
    }

    public Long getId() { return id; }
    public TradeTransaction getTransaction() { return transaction; }
    public User getProposer() { return proposer; }
    public String getLocationEncrypted() { return locationEncrypted; }
    public Instant getMeetingAt() { return meetingAt; }
    public String getStatus() { return status; }
}
