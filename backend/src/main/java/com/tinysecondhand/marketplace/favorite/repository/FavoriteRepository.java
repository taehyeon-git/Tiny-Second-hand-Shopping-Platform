package com.tinysecondhand.marketplace.favorite.repository;

import com.tinysecondhand.marketplace.favorite.entity.Favorite;
import java.util.Optional;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {
    Optional<Favorite> findByUserIdAndProductId(Long userId, Long productId);
    boolean existsByUserIdAndProductId(Long userId, Long productId);
    Page<Favorite> findAllByUserId(Long userId, Pageable pageable);
    List<Favorite> findAllByProductId(Long productId);
}
