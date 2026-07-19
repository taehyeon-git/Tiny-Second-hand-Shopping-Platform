package com.tinysecondhand.marketplace.product.repository;

import com.tinysecondhand.marketplace.product.entity.ProductImage;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductImageRepository extends JpaRepository<ProductImage, Long> {
    List<ProductImage> findAllByProductIdOrderBySortOrderAsc(Long productId);
    List<ProductImage> findAllByProductIdInOrderByProductIdAscSortOrderAsc(List<Long> productIds);
    long countByProductId(Long productId);
}
