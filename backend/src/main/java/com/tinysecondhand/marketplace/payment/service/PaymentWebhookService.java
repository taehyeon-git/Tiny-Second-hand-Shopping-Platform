package com.tinysecondhand.marketplace.payment.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.payment.dto.PaymentWebhookDtos;
import com.tinysecondhand.marketplace.payment.entity.Payment;
import com.tinysecondhand.marketplace.payment.entity.PaymentEvent;
import com.tinysecondhand.marketplace.payment.repository.PaymentEventRepository;
import com.tinysecondhand.marketplace.payment.repository.PaymentRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentWebhookService {
    private final PaymentRepository payments;
    private final PaymentEventRepository events;
    private final byte[] secret;

    public PaymentWebhookService(
            PaymentRepository payments,
            PaymentEventRepository events,
            @Value("${app.payment.webhook-secret}") String webhookSecret) {
        this.payments = payments;
        this.events = events;
        this.secret = webhookSecret.getBytes(StandardCharsets.UTF_8);
    }

    @Transactional
    public PaymentWebhookDtos.Response receive(PaymentWebhookDtos.Request request, String signature) {
        String canonical = canonical(request);
        if (signature == null || !MessageDigest.isEqual(
                hmac(canonical).getBytes(StandardCharsets.US_ASCII),
                signature.trim().toLowerCase().getBytes(StandardCharsets.US_ASCII))) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "결제 웹훅 서명이 올바르지 않습니다.");
        }

        var existing = events.findByProviderEventId(request.providerEventId());
        if (existing.isPresent()) {
            PaymentEvent event = existing.get();
            return new PaymentWebhookDtos.Response(
                    event.getId(), event.getProviderEventId(), true, event.getProcessedAt());
        }

        Payment payment = payments.findById(request.paymentId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        PaymentEvent event = new PaymentEvent(
                payment,
                request.providerEventId(),
                request.eventType(),
                true,
                sha256(canonical));
        event.markProcessed();
        events.save(event);
        return new PaymentWebhookDtos.Response(
                event.getId(), event.getProviderEventId(), false, event.getProcessedAt());
    }

    private String canonical(PaymentWebhookDtos.Request request) {
        return request.providerEventId() + ":" + request.paymentId() + ":" + request.eventType();
    }

    private String hmac(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("웹훅 서명을 계산할 수 없습니다.", exception);
        }
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("웹훅 해시를 계산할 수 없습니다.", exception);
        }
    }
}
