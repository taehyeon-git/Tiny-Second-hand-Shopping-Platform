package com.tinysecondhand.marketplace.payment.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.payment.dto.PaymentDtos;
import com.tinysecondhand.marketplace.payment.entity.Payment;
import com.tinysecondhand.marketplace.payment.entity.PaymentEvent;
import com.tinysecondhand.marketplace.payment.repository.PaymentEventRepository;
import com.tinysecondhand.marketplace.payment.repository.PaymentRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TossWebhookPersistenceService {
    private final PaymentRepository payments;
    private final PaymentEventRepository events;
    private final PaymentTransactionService transactions;

    public TossWebhookPersistenceService(
            PaymentRepository payments,
            PaymentEventRepository events,
            PaymentTransactionService transactions) {
        this.payments = payments;
        this.events = events;
        this.transactions = transactions;
    }

    @Transactional
    public PaymentDtos.TossWebhookResponse record(
            String transmissionId,
            String payloadHash,
            PaymentDtos.TossWebhookRequest request,
            String verifiedStatus) {
        var existing = events.findByProviderEventId(transmissionId);
        if (existing.isPresent()) {
            PaymentEvent event = existing.get();
            if (!MessageDigest.isEqual(
                    event.getPayloadHash().getBytes(StandardCharsets.US_ASCII),
                    payloadHash.getBytes(StandardCharsets.US_ASCII))) {
                throw new BusinessException(
                        ErrorCode.INVALID_REQUEST,
                        "동일 웹훅 전송 ID의 본문이 일치하지 않습니다.");
            }
            return new PaymentDtos.TossWebhookResponse(
                    transmissionId, true, event.getProcessedAt());
        }

        Payment payment = payments.findByProviderOrderId(request.data().orderId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!"TOSS_TEST".equals(payment.getProvider())
                || !request.data().paymentKey().equals(payment.getProviderPaymentId())
                || payment.getAmount() != request.data().totalAmount()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "토스 웹훅 결제 정보가 일치하지 않습니다.");
        }
        transactions.applyTossWebhookStatus(
                payment.getId(),
                request.data().paymentKey(),
                request.data().orderId(),
                request.data().totalAmount(),
                verifiedStatus);
        PaymentEvent event = new PaymentEvent(
                payment,
                transmissionId,
                request.eventType(),
                false,
                payloadHash);
        event.markProcessed();
        events.saveAndFlush(event);
        return new PaymentDtos.TossWebhookResponse(
                transmissionId, false, event.getProcessedAt());
    }
}
