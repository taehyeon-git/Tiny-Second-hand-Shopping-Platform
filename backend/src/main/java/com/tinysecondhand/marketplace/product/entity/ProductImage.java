package com.tinysecondhand.marketplace.product.entity;

import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "product_images")
public class ProductImage extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(name = "storage_key", nullable = false, unique = true, length = 500)
    private String storageKey;

    @Column(name = "original_filename", nullable = false)
    private String originalFilename;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "image_url", nullable = false, length = 700)
    private String imageUrl;

    @Column(name = "thumbnail_url", length = 700)
    private String thumbnailUrl;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "is_primary", nullable = false)
    private boolean primary;

    protected ProductImage() {}

    public ProductImage(
            Product product,
            String storageKey,
            String originalFilename,
            String contentType,
            long sizeBytes,
            String imageUrl,
            String thumbnailUrl,
            int sortOrder,
            boolean primary) {
        this.product = product;
        this.storageKey = storageKey;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.imageUrl = imageUrl;
        this.thumbnailUrl = thumbnailUrl;
        this.sortOrder = sortOrder;
        this.primary = primary;
    }

    public void setPrimary(boolean primary) { this.primary = primary; }
    public void reorder(int order) { this.sortOrder = order; }
    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public String getStorageKey() { return storageKey; }
    public String getImageUrl() { return imageUrl; }
    public String getThumbnailUrl() { return thumbnailUrl; }
    public int getSortOrder() { return sortOrder; }
    public boolean isPrimary() { return primary; }
}
