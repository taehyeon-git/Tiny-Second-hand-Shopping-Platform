package com.tinysecondhand.marketplace.trade.repository;

import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.entity.TradeTransaction;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TradeTransactionRepository extends JpaRepository<TradeTransaction, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TradeTransaction t where t.id = :id")
    Optional<TradeTransaction> findByIdForUpdate(@Param("id") Long id);

    List<TradeTransaction> findAllByProductIdAndStatus(Long productId, TradeStatus status);

    boolean existsByProductIdAndStatusIn(Long productId, Collection<TradeStatus> statuses);

    List<TradeTransaction> findAllByProductIdAndStatusIn(
            Long productId, Collection<TradeStatus> statuses);

    @Query("""
            select t from TradeTransaction t
            where t.buyer.id = :userId or t.seller.id = :userId
            order by t.createdAt desc
            """)
    List<TradeTransaction> findMine(@Param("userId") Long userId);
    long countByStatus(TradeStatus status);
}
