package com.tinysecondhand.marketplace.payment.repository;

import com.tinysecondhand.marketplace.payment.entity.PaymentEvent;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentEventRepository extends JpaRepository<PaymentEvent, Long> {
    Optional<PaymentEvent> findByProviderEventId(String providerEventId);
}
