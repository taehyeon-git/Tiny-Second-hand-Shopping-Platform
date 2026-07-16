package com.tinysecondhand.marketplace.product.entity;

import com.tinysecondhand.marketplace.category.entity.Category;
import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "products")
public class Product extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id")
    private User seller;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(nullable = false)
    private long price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductCondition condition;

    @Enumerated(EnumType.STRING)
    @Column(name = "sale_status", nullable = false, length = 20)
    private SaleStatus saleStatus;

    @Column(nullable = false, length = 100)
    private String region;

    @Column(precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(precision = 10, scale = 7)
    private BigDecimal longitude;

    @Enumerated(EnumType.STRING)
    @Column(name = "trade_method", nullable = false, length = 20)
    private TradeMethod tradeMethod;

    @Column(name = "shipping_fee_included", nullable = false)
    private boolean shippingFeeIncluded;

    @Column(name = "view_count", nullable = false)
    private long viewCount;

    @Column(name = "favorite_count", nullable = false)
    private long favoriteCount;

    @Column(name = "hidden_reason", length = 500)
    private String hiddenReason;

    @Version
    private long version;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @OneToMany(mappedBy = "product")
    @OrderBy("sortOrder ASC, id ASC")
    private List<ProductImage> images = new ArrayList<>();

    protected Product() {}

    public Product(
            User seller,
            Category category,
            String title,
            String description,
            long price,
            ProductCondition condition,
            String region,
            BigDecimal latitude,
            BigDecimal longitude,
            TradeMethod tradeMethod,
            boolean shippingFeeIncluded) {
        validatePrice(price);
        this.seller = seller;
        this.category = category;
        this.title = title.trim();
        this.description = description.trim();
        this.price = price;
        this.condition = condition;
        this.saleStatus = SaleStatus.ON_SALE;
        this.region = region.trim();
        this.latitude = latitude;
        this.longitude = longitude;
        this.tradeMethod = tradeMethod;
        this.shippingFeeIncluded = shippingFeeIncluded;
    }

    public void update(
            Category category,
            String title,
            String description,
            long price,
            ProductCondition condition,
            String region,
            BigDecimal latitude,
            BigDecimal longitude,
            TradeMethod tradeMethod,
            boolean shippingFeeIncluded) {
        if (saleStatus == SaleStatus.SOLD || saleStatus == SaleStatus.DELETED) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        validatePrice(price);
        this.category = category;
        this.title = title.trim();
        this.description = description.trim();
        this.price = price;
        this.condition = condition;
        this.region = region.trim();
        this.latitude = latitude;
        this.longitude = longitude;
        this.tradeMethod = tradeMethod;
        this.shippingFeeIncluded = shippingFeeIncluded;
    }

    public void changeSaleStatus(SaleStatus target) {
        boolean allowed = switch (saleStatus) {
            case ON_SALE -> target == SaleStatus.RESERVED || target == SaleStatus.HIDDEN || target == SaleStatus.DELETED;
            case RESERVED -> target == SaleStatus.ON_SALE || target == SaleStatus.SOLD || target == SaleStatus.HIDDEN;
            case HIDDEN -> target == SaleStatus.ON_SALE || target == SaleStatus.DELETED;
            case SOLD, DELETED -> false;
        };
        if (!allowed) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        saleStatus = target;
        if (target == SaleStatus.DELETED) {
            deletedAt = Instant.now();
        }
    }

    public void hide(String reason) {
        saleStatus = SaleStatus.HIDDEN;
        hiddenReason = reason;
    }

    private void validatePrice(long value) {
        if (value <= 0 || value > 1_000_000_000L) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "가격은 1원 이상 10억원 이하여야 합니다.");
        }
    }

    public Long getId() { return id; }
    public User getSeller() { return seller; }
    public Category getCategory() { return category; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public long getPrice() { return price; }
    public ProductCondition getCondition() { return condition; }
    public SaleStatus getSaleStatus() { return saleStatus; }
    public String getRegion() { return region; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public TradeMethod getTradeMethod() { return tradeMethod; }
    public boolean isShippingFeeIncluded() { return shippingFeeIncluded; }
    public long getViewCount() { return viewCount; }
    public long getFavoriteCount() { return favoriteCount; }
    public String getHiddenReason() { return hiddenReason; }
    public List<ProductImage> getImages() { return images; }
}
