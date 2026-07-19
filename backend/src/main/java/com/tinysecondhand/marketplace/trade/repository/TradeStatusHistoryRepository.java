package com.tinysecondhand.marketplace.trade.repository;

import com.tinysecondhand.marketplace.trade.entity.TradeStatusHistory;
import java.util.List;
import java.util.Optional;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TradeStatusHistoryRepository extends JpaRepository<TradeStatusHistory, Long> {
    List<TradeStatusHistory> findAllByTransactionIdOrderByIdAsc(Long transactionId);

    Optional<TradeStatusHistory> findTopByTransactionIdAndToStatusOrderByIdDesc(
            Long transactionId, TradeStatus toStatus);
}
