package com.tinysecondhand.marketplace.product.repository;

import com.tinysecondhand.marketplace.product.entity.Product;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    List<Product> findAllBySellerIdAndSaleStatusNotOrderByCreatedAtDesc(
            Long sellerId, SaleStatus status, Pageable pageable);

    @Modifying
    @Query("update Product p set p.viewCount = p.viewCount + 1 where p.id = :id")
    int incrementViewCount(@Param("id") Long id);

    @Modifying
    @Query("update Product p set p.favoriteCount = p.favoriteCount + 1 where p.id = :id")
    int incrementFavoriteCount(@Param("id") Long id);

    @Modifying
    @Query("update Product p set p.favoriteCount = case when p.favoriteCount > 0 then p.favoriteCount - 1 else 0 end where p.id = :id")
    int decrementFavoriteCount(@Param("id") Long id);

    List<Product> findTop20BySaleStatusOrderByFavoriteCountDescCreatedAtDesc(SaleStatus status);
    List<Product> findTop20BySaleStatusOrderByCreatedAtDesc(SaleStatus status);
    List<Product> findTop20ByCategoryIdAndSaleStatusOrderByCreatedAtDesc(Long categoryId, SaleStatus status);
    long countBySaleStatus(SaleStatus status);

    @Query("""
            select min(p.price), avg(p.price), max(p.price), count(p)
            from Product p
            where p.category.id = :categoryId
              and p.condition = :condition
              and p.saleStatus in (
                com.tinysecondhand.marketplace.product.entity.SaleStatus.ON_SALE,
                com.tinysecondhand.marketplace.product.entity.SaleStatus.SOLD
              )
            """)
    Object[] priceStatistics(
            @Param("categoryId") Long categoryId,
            @Param("condition") com.tinysecondhand.marketplace.product.entity.ProductCondition condition);

    @Query("""
            select p from Product p
            where :query = '' or lower(p.title) like lower(concat('%', :query, '%'))
            order by p.createdAt desc
            """)
    org.springframework.data.domain.Page<Product> searchAdmin(
            @Param("query") String query, org.springframework.data.domain.Pageable pageable);
}
