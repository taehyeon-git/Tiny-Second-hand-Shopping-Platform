package com.tinysecondhand.marketplace.payment.repository;

import com.tinysecondhand.marketplace.payment.entity.Payment;
import com.tinysecondhand.marketplace.payment.entity.PaymentStatus;
import java.util.Optional;
import java.util.Collection;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);
    Optional<Payment> findByProviderOrderId(String providerOrderId);
    Optional<Payment> findFirstByTransactionIdAndStatusInOrderByCreatedAtDesc(
            Long transactionId, Collection<PaymentStatus> statuses);
    Optional<Payment> findFirstByTransactionIdAndStatusOrderByCreatedAtDesc(
            Long transactionId, PaymentStatus status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findByIdForUpdate(@Param("id") Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.providerOrderId = :providerOrderId")
    Optional<Payment> findByProviderOrderIdForUpdate(
            @Param("providerOrderId") String providerOrderId);
    long countByStatus(PaymentStatus status);
}
