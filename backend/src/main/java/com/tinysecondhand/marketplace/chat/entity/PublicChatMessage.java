package com.tinysecondhand.marketplace.chat.entity;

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
@Table(name = "public_chat_messages")
public class PublicChatMessage extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "channel_id")
    private PublicChatChannel channel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id")
    private User sender;

    @Column(nullable = false, length = 1000)
    private String content;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected PublicChatMessage() {}

    public PublicChatMessage(PublicChatChannel channel, User sender, String content) {
        this.channel = channel;
        this.sender = sender;
        this.content = content;
    }

    public void delete() { deletedAt = Instant.now(); }

    public Long getId() { return id; }
    public PublicChatChannel getChannel() { return channel; }
    public User getSender() { return sender; }
    public String getContent() { return deletedAt == null ? content : "관리자에 의해 삭제된 메시지입니다."; }
}
