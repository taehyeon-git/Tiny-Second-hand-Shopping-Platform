package com.tinysecondhand.marketplace.admin.entity;

import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "prohibited_keywords")
public class ProhibitedKeyword extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String keyword;

    @Column(nullable = false)
    private int severity;

    @Column(nullable = false)
    private boolean enabled = true;

    protected ProhibitedKeyword() {}

    public ProhibitedKeyword(String keyword, int severity) {
        this.keyword = keyword.trim().toLowerCase();
        this.severity = severity;
    }

    public void update(int severity, boolean enabled) {
        this.severity = severity;
        this.enabled = enabled;
    }

    public Long getId() { return id; }
    public String getKeyword() { return keyword; }
    public int getSeverity() { return severity; }
    public boolean isEnabled() { return enabled; }
}
