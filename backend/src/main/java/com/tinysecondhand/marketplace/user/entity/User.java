package com.tinysecondhand.marketplace.user.entity;

import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;

@Entity
@Table(name = "users")
public class User extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "login_id", nullable = false, unique = true, length = 50)
    private String loginId;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(nullable = false, unique = true, length = 40)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status;

    @Column(name = "login_failed_count", nullable = false)
    private int loginFailedCount;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "session_version", nullable = false)
    private int sessionVersion;

    protected User() {}

    public User(String email, String loginId, String passwordHash, String nickname, UserRole role) {
        this.email = email.toLowerCase().trim();
        this.loginId = loginId.trim();
        this.passwordHash = passwordHash;
        this.nickname = nickname.trim();
        this.role = role;
        this.status = UserStatus.ACTIVE;
    }

    public void recordLoginSuccess() {
        loginFailedCount = 0;
        lockedUntil = null;
        lastLoginAt = Instant.now();
    }

    public void recordLoginFailure() {
        loginFailedCount++;
        if (loginFailedCount >= 5) {
            lockedUntil = Instant.now().plus(Duration.ofMinutes(15));
            loginFailedCount = 0;
        }
    }

    public boolean isTemporarilyLocked() {
        return lockedUntil != null && lockedUntil.isAfter(Instant.now());
    }

    public void changePassword(String newPasswordHash) {
        passwordHash = newPasswordHash;
        sessionVersion++;
    }

    public void updatePublicProfile(String newNickname) {
        nickname = newNickname.trim();
    }

    public void suspend() {
        status = UserStatus.SUSPENDED;
        sessionVersion++;
    }

    public void activate() {
        status = UserStatus.ACTIVE;
    }

    public void ban() {
        status = UserStatus.BANNED;
        sessionVersion++;
    }

    public void withdraw() {
        status = UserStatus.WITHDRAWN;
        sessionVersion++;
        deletedAt = Instant.now();
        email = "withdrawn-" + id + "@deleted.invalid";
        loginId = "withdrawn-" + id;
        nickname = "탈퇴한 사용자 " + id;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getLoginId() { return loginId; }
    public String getPasswordHash() { return passwordHash; }
    public String getNickname() { return nickname; }
    public UserRole getRole() { return role; }
    public UserStatus getStatus() { return status; }
    public int getLoginFailedCount() { return loginFailedCount; }
    public Instant getLockedUntil() { return lockedUntil; }
    public Instant getLastLoginAt() { return lastLoginAt; }
    public int getSessionVersion() { return sessionVersion; }
}
