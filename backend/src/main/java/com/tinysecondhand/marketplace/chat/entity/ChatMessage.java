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
@Table(name = "chat_messages")
public class ChatMessage extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chat_room_id")
    private ChatRoom room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id")
    private User sender;

    @Column(name = "message_type", nullable = false, length = 20)
    private String messageType;

    @Column(nullable = false, length = 2000)
    private String content;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected ChatMessage() {}

    public ChatMessage(ChatRoom room, User sender, String content, String messageType) {
        this.room = room;
        this.sender = sender;
        this.content = content;
        this.messageType = messageType;
    }

    public Long getId() { return id; }
    public ChatRoom getRoom() { return room; }
    public User getSender() { return sender; }
    public String getMessageType() { return messageType; }
    public String getContent() { return deletedAt == null ? content : "삭제된 메시지입니다."; }
}
