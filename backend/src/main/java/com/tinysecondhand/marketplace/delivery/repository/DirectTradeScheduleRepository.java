package com.tinysecondhand.marketplace.delivery.repository;

import com.tinysecondhand.marketplace.delivery.entity.DirectTradeSchedule;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DirectTradeScheduleRepository extends JpaRepository<DirectTradeSchedule, Long> {
    List<DirectTradeSchedule> findAllByTransactionIdOrderByCreatedAtDesc(Long transactionId);
}
