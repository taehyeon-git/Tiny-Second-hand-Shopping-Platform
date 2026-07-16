package com.tinysecondhand.marketplace.chat.entity;

import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "public_chat_channels")
public class PublicChatChannel extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "channel_type", nullable = false, length = 20)
    private String channelType;

    @Column(name = "reference_key", length = 100)
    private String referenceKey;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private boolean locked;

    protected PublicChatChannel() {}

    public void setLocked(boolean locked) { this.locked = locked; }
    public Long getId() { return id; }
    public String getChannelType() { return channelType; }
    public String getReferenceKey() { return referenceKey; }
    public String getName() { return name; }
    public boolean isLocked() { return locked; }
}
