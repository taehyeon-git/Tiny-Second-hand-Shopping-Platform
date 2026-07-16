package com.tinysecondhand.marketplace.trade.entity;

import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.product.entity.Product;
import com.tinysecondhand.marketplace.product.entity.TradeMethod;
import com.tinysecondhand.marketplace.trade.policy.TradeStatusPolicy;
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
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "transactions")
public class TradeTransaction extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "buyer_id")
    private User buyer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id")
    private User seller;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TradeStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "trade_method", nullable = false, length = 20)
    private TradeMethod tradeMethod;

    @Column(name = "agreed_price", nullable = false)
    private long agreedPrice;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Version
    private long version;

    protected TradeTransaction() {}

    public TradeTransaction(Product product, User buyer, User seller, TradeMethod tradeMethod) {
        this.product = product;
        this.buyer = buyer;
        this.seller = seller;
        this.tradeMethod = tradeMethod;
        this.agreedPrice = product.getPrice();
        this.status = TradeStatus.REQUESTED;
    }

    public TradeStatus transition(TradeStatus target, TradeStatusPolicy policy) {
        TradeStatus from = status;
        if (!policy.canTransition(from, target)) {
            throw new BusinessException(
                    ErrorCode.INVALID_STATE,
                    from + " 상태에서 " + target + " 상태로 변경할 수 없습니다.");
        }
        status = target;
        if (target == TradeStatus.ACCEPTED) {
            acceptedAt = Instant.now();
        }
        if (target == TradeStatus.COMPLETED) {
            completedAt = Instant.now();
        }
        return from;
    }

    public boolean isParty(Long userId) {
        return buyer.getId().equals(userId) || seller.getId().equals(userId);
    }

    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public User getBuyer() { return buyer; }
    public User getSeller() { return seller; }
    public TradeStatus getStatus() { return status; }
    public TradeMethod getTradeMethod() { return tradeMethod; }
    public long getAgreedPrice() { return agreedPrice; }
    public Instant getAcceptedAt() { return acceptedAt; }
    public Instant getCompletedAt() { return completedAt; }
}
