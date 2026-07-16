package com.tinysecondhand.marketplace.payment.repository;

import com.tinysecondhand.marketplace.payment.entity.Payment;
import com.tinysecondhand.marketplace.payment.entity.PaymentStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);
    Optional<Payment> findFirstByTransactionIdAndStatusOrderByCreatedAtDesc(
            Long transactionId, PaymentStatus status);
    long countByStatus(PaymentStatus status);
}
