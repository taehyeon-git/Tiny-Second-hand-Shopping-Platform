package com.tinysecondhand.marketplace.product.dto;

import com.tinysecondhand.marketplace.product.entity.ProductCondition;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.product.entity.TradeMethod;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class ProductDtos {
    private ProductDtos() {}

    public record ProductRequest(
            @NotNull Long categoryId,
            @NotBlank @Size(min = 2, max = 120) String title,
            @NotBlank @Size(min = 10, max = 10000) String description,
            @Min(1) @Max(1_000_000_000) long price,
            @NotNull ProductCondition condition,
            @NotBlank @Size(max = 100) String region,
            @DecimalMin("-90.0") @DecimalMax("90.0") BigDecimal latitude,
            @DecimalMin("-180.0") @DecimalMax("180.0") BigDecimal longitude,
            @NotNull TradeMethod tradeMethod,
            boolean shippingFeeIncluded) {}

    public record ProductSummary(
            Long id,
            String title,
            long price,
            ProductCondition condition,
            SaleStatus saleStatus,
            String region,
            TradeMethod tradeMethod,
            long viewCount,
            long favoriteCount,
            String thumbnailUrl,
            Instant createdAt) {}

    public record ProductDetail(
            Long id,
            Long sellerId,
            String sellerNickname,
            Long categoryId,
            String categoryName,
            String title,
            String description,
            long price,
            ProductCondition condition,
            SaleStatus saleStatus,
            String region,
            TradeMethod tradeMethod,
            boolean shippingFeeIncluded,
            long viewCount,
            long favoriteCount,
            boolean favorite,
            List<ImageResponse> images,
            Instant createdAt,
            Instant updatedAt) {}

    public record ImageResponse(
            Long id, String imageUrl, String thumbnailUrl, int sortOrder, boolean primary) {}

    public record ImageOrderRequest(
            @NotNull @Size(min = 1, max = 8) List<@NotNull Long> imageIds,
            @NotNull Long primaryImageId) {}

    public record SaleStatusRequest(@NotNull SaleStatus status) {}

    public record SearchCriteria(
            String keyword,
            Long categoryId,
            Long minPrice,
            Long maxPrice,
            ProductCondition condition,
            SaleStatus saleStatus,
            TradeMethod tradeMethod,
            String region,
            BigDecimal latitude,
            BigDecimal longitude,
            Double radiusKm,
            Boolean includeSold,
            String sort,
            int page,
            int size) {}

    public record FavoriteResponse(boolean favorite, long favoriteCount) {}
}
