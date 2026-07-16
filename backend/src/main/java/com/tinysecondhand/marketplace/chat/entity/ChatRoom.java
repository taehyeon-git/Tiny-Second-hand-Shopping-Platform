package com.tinysecondhand.marketplace.chat.entity;

import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import com.tinysecondhand.marketplace.product.entity.Product;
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
@Table(name = "chat_rooms")
public class ChatRoom extends BaseEntity {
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

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "last_message_at")
    private Instant lastMessageAt;

    protected ChatRoom() {}

    public ChatRoom(Product product, User buyer, User seller) {
        this.product = product;
        this.buyer = buyer;
        this.seller = seller;
    }

    public boolean isMember(Long userId) {
        return buyer.getId().equals(userId) || seller.getId().equals(userId);
    }

    public void touch() {
        lastMessageAt = Instant.now();
    }

    public void leave() {
        active = false;
    }

    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public User getBuyer() { return buyer; }
    public User getSeller() { return seller; }
    public boolean isActive() { return active; }
    public Instant getLastMessageAt() { return lastMessageAt; }
}
