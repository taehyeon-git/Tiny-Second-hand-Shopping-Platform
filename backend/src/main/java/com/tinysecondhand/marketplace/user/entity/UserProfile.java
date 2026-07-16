package com.tinysecondhand.marketplace.user.entity;

import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "user_profiles")
public class UserProfile extends BaseEntity {
    @Id
    @Column(name = "user_id")
    private Long userId;

    @MapsId
    @OneToOne(optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(length = 500)
    private String bio;

    @Column(length = 100)
    private String region;

    @Column(precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(precision = 10, scale = 7)
    private BigDecimal longitude;

    @Column(name = "profile_image_url", length = 500)
    private String profileImageUrl;

    @Column(name = "average_rating", nullable = false, precision = 3, scale = 2)
    private BigDecimal averageRating = BigDecimal.ZERO;

    @Column(name = "review_count", nullable = false)
    private int reviewCount;

    protected UserProfile() {}

    public UserProfile(User user, String region) {
        this.user = user;
        this.region = region;
    }

    public void update(String bio, String region, BigDecimal latitude, BigDecimal longitude) {
        this.bio = bio;
        this.region = region;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public void updateImage(String imageUrl) {
        this.profileImageUrl = imageUrl;
    }

    public void updateRating(BigDecimal averageRating, int reviewCount) {
        this.averageRating = averageRating;
        this.reviewCount = reviewCount;
    }

    public Long getUserId() { return userId; }
    public User getUser() { return user; }
    public String getBio() { return bio; }
    public String getRegion() { return region; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public String getProfileImageUrl() { return profileImageUrl; }
    public BigDecimal getAverageRating() { return averageRating; }
    public int getReviewCount() { return reviewCount; }
}
