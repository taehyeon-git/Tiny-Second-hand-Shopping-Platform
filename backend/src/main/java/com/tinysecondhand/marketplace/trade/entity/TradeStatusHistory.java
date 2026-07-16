package com.tinysecondhand.marketplace.trade.entity;

import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import com.tinysecondhand.marketplace.user.entity.User;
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

@Entity
@Table(name = "transaction_status_histories")
public class TradeStatusHistory extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id")
    private TradeTransaction transaction;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 40)
    private TradeStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 40)
    private TradeStatus toStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private User actor;

    @Column(length = 500)
    private String reason;

    protected TradeStatusHistory() {}

    public TradeStatusHistory(
            TradeTransaction transaction,
            TradeStatus fromStatus,
            TradeStatus toStatus,
            User actor,
            String reason) {
        this.transaction = transaction;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.actor = actor;
        this.reason = reason;
    }

    public TradeStatus getFromStatus() { return fromStatus; }
    public TradeStatus getToStatus() { return toStatus; }
    public User getActor() { return actor; }
    public String getReason() { return reason; }
}
