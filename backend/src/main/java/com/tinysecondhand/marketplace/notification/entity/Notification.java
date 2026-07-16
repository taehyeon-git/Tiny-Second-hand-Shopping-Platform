package com.tinysecondhand.marketplace.notification.entity;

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
@Table(name = "notifications")
public class Notification extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "notification_type", nullable = false, length = 50)
    private String notificationType;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 1000)
    private String body;

    @Column(name = "target_url", length = 500)
    private String targetUrl;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected Notification() {}

    public Notification(User user, String type, String title, String body, String targetUrl) {
        this.user = user;
        this.notificationType = type;
        this.title = title;
        this.body = body;
        this.targetUrl = targetUrl;
    }

    public void read() { readAt = Instant.now(); }
    public void delete() { deletedAt = Instant.now(); }
    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getNotificationType() { return notificationType; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public String getTargetUrl() { return targetUrl; }
    public Instant getReadAt() { return readAt; }
}
