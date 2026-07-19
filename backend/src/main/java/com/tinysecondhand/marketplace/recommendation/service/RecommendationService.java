package com.tinysecondhand.marketplace.recommendation.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.product.dto.ProductDtos;
import com.tinysecondhand.marketplace.product.entity.Product;
import com.tinysecondhand.marketplace.product.entity.ProductCondition;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.product.repository.ProductRepository;
import com.tinysecondhand.marketplace.product.repository.ProductViewRepository;
import com.tinysecondhand.marketplace.product.service.ProductService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecommendationService {
    private final ProductRepository products;
    private final ProductService productService;
    private final JdbcTemplate jdbc;
    private final ProductViewRepository views;

    public RecommendationService(
            ProductRepository products,
            ProductService productService,
            JdbcTemplate jdbc,
            ProductViewRepository views) {
        this.products = products;
        this.productService = productService;
        this.jdbc = jdbc;
        this.views = views;
    }

    @Transactional(readOnly = true)
    public List<ProductDtos.ProductSummary> recent(Long userId) {
        Map<Long, Product> distinct = new LinkedHashMap<>();
        views.findRecent(userId, org.springframework.data.domain.PageRequest.of(0, 100))
                .forEach(product -> distinct.putIfAbsent(product.getId(), product));
        List<Product> products = distinct.values().stream()
                .filter(product -> product.getSaleStatus() != SaleStatus.DELETED
                        && product.getSaleStatus() != SaleStatus.HIDDEN)
                .limit(30)
                .toList();
        return productService.summaries(products);
    }

    @Transactional(readOnly = true)
    public List<ProductDtos.ProductSummary> recommend(Long userId) {
        Long preferredCategory = userId == null ? null : jdbc.query("""
                select p.category_id
                from favorites f join products p on p.id = f.product_id
                where f.user_id = ?
                group by p.category_id
                order by count(*) desc
                limit 1
                """, rs -> rs.next() ? rs.getLong(1) : null, userId);
        Map<Long, Product> ordered = new LinkedHashMap<>();
        if (preferredCategory != null) {
            products.findTop20ByCategoryIdAndSaleStatusOrderByCreatedAtDesc(
                    preferredCategory, SaleStatus.ON_SALE).forEach(item -> ordered.put(item.getId(), item));
        }
        products.findTop20BySaleStatusOrderByFavoriteCountDescCreatedAtDesc(SaleStatus.ON_SALE)
                .forEach(item -> ordered.putIfAbsent(item.getId(), item));
        products.findTop20BySaleStatusOrderByCreatedAtDesc(SaleStatus.ON_SALE)
                .forEach(item -> ordered.putIfAbsent(item.getId(), item));
        return productService.summaries(ordered.values().stream().limit(20).toList());
    }

    @Transactional(readOnly = true)
    public PriceRecommendation price(Long categoryId, ProductCondition condition) {
        Object[] row = products.priceStatistics(categoryId, condition);
        if (row == null || row.length < 4 || ((Number) row[3]).longValue() < 3) {
            return new PriceRecommendation(false, null, null, null, 0,
                    "비슷한 상품 데이터가 부족해 아직 가격을 추천할 수 없습니다.");
        }
        long minimum = ((Number) row[0]).longValue();
        long average = Math.round(((Number) row[1]).doubleValue());
        long maximum = ((Number) row[2]).longValue();
        int samples = ((Number) row[3]).intValue();
        long low = Math.max(minimum, Math.round(average * 0.8));
        long high = Math.min(maximum, Math.round(average * 1.2));
        return new PriceRecommendation(true, low, high, average, samples,
                "최근 같은 카테고리와 상품 상태의 가격을 기준으로 계산했습니다.");
    }

    public record PriceRecommendation(
            boolean available,
            Long minimum,
            Long maximum,
            Long average,
            int sampleCount,
            String explanation) {}
}
