package com.tinysecondhand.marketplace.review.repository;

import com.tinysecondhand.marketplace.review.entity.Review;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    boolean existsByTransactionIdAndReviewerId(Long transactionId, Long reviewerId);
    List<Review> findAllByRevieweeIdOrderByCreatedAtDesc(Long revieweeId);

    @Query("select avg(r.rating) from Review r where r.reviewee.id = :userId and r.hiddenAt is null and r.deletedAt is null")
    Double averageVisibleRating(@Param("userId") Long userId);

    long countByRevieweeIdAndHiddenAtIsNullAndDeletedAtIsNull(Long userId);
}
