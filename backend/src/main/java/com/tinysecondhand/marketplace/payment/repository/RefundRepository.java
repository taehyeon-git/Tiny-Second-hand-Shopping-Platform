package com.tinysecondhand.marketplace.payment.repository;

import com.tinysecondhand.marketplace.payment.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefundRepository extends JpaRepository<Refund, Long> {
    boolean existsByPaymentId(Long paymentId);
}
