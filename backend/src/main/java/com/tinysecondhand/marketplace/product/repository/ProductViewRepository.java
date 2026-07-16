package com.tinysecondhand.marketplace.product.repository;

import com.tinysecondhand.marketplace.product.entity.ProductView;
import org.springframework.data.jpa.repository.JpaRepository;
import com.tinysecondhand.marketplace.product.entity.Product;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductViewRepository extends JpaRepository<ProductView, Long> {
    @Query("select v.product from ProductView v where v.user.id = :userId order by v.viewedAt desc")
    List<Product> findRecent(@Param("userId") Long userId, Pageable pageable);
}
