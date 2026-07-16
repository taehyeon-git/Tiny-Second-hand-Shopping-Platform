package com.tinysecondhand.marketplace.announcement.entity;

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
@Table(name = "announcements")
public class Announcement extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Column(nullable = false)
    private boolean pinned;

    @Column(name = "visible_from")
    private Instant visibleFrom;

    @Column(name = "visible_until")
    private Instant visibleUntil;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected Announcement() {}

    public Announcement(
            String title, String content, boolean pinned, Instant visibleFrom, Instant visibleUntil, User createdBy) {
        this.title = title;
        this.content = content;
        this.pinned = pinned;
        this.visibleFrom = visibleFrom;
        this.visibleUntil = visibleUntil;
        this.createdBy = createdBy;
    }

    public void update(String title, String content, boolean pinned, Instant visibleFrom, Instant visibleUntil) {
        this.title = title;
        this.content = content;
        this.pinned = pinned;
        this.visibleFrom = visibleFrom;
        this.visibleUntil = visibleUntil;
    }

    public void delete() { deletedAt = Instant.now(); }
    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public boolean isPinned() { return pinned; }
    public Instant getVisibleFrom() { return visibleFrom; }
    public Instant getVisibleUntil() { return visibleUntil; }
}
