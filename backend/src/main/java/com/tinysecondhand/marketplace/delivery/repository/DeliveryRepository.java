package com.tinysecondhand.marketplace.delivery.repository;

import com.tinysecondhand.marketplace.delivery.entity.Delivery;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {
    boolean existsByTransactionId(Long transactionId);

    Optional<Delivery> findByTransactionId(Long transactionId);
}
