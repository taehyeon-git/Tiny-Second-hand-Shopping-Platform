package com.tinysecondhand.marketplace.trade.repository;

import com.tinysecondhand.marketplace.trade.entity.TradeStatusHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TradeStatusHistoryRepository extends JpaRepository<TradeStatusHistory, Long> {
    List<TradeStatusHistory> findAllByTransactionIdOrderByIdAsc(Long transactionId);
}
