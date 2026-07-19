package com.tinysecondhand.marketplace.payment.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.payment.dto.PaymentDtos;
import com.tinysecondhand.marketplace.payment.provider.PaymentProvider;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.springframework.stereotype.Service;

@Service
public class TossPaymentWebhookService {
    private final PaymentProvider provider;
    private final PaymentTransactionService transactions;
    private final TossWebhookPersistenceService persistence;

    public TossPaymentWebhookService(
            PaymentProvider provider,
            PaymentTransactionService transactions,
            TossWebhookPersistenceService persistence) {
        this.provider = provider;
        this.transactions = transactions;
        this.persistence = persistence;
    }

    public PaymentDtos.TossWebhookResponse receive(
            String transmissionId,
            PaymentDtos.TossWebhookRequest request) {
        if (!"TOSS_TEST".equals(provider.name())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "토스 테스트 Provider가 활성화되어 있지 않습니다.");
        }
        if (transmissionId == null || !transmissionId.matches("[A-Za-z0-9_-]{8,120}")) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "유효한 토스 웹훅 전송 ID가 필요합니다.");
        }
        PaymentTransactionService.PaymentSnapshot payment =
                transactions.paymentByProviderOrderId(request.data().orderId());
        if (!"TOSS_TEST".equals(payment.provider())
                || !request.data().paymentKey().equals(payment.providerPaymentId())
                || payment.amount() != request.data().totalAmount()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "토스 웹훅 결제 정보가 일치하지 않습니다.");
        }

        PaymentProvider.PaymentResult remote = provider.getPaymentStatus(request.data().paymentKey());
        String bodyStatus = canonicalStatus(request.data().status());
        if (!remote.success()
                || !request.data().orderId().equals(remote.providerOrderId())
                || !Long.valueOf(request.data().totalAmount()).equals(remote.totalAmount())
                || !bodyStatus.equals(remote.status())) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "토스 결제 조회 결과가 웹훅과 일치하지 않습니다.");
        }
        return persistence.record(transmissionId, payloadHash(transmissionId, request), request, remote.status());
    }

    private String canonicalStatus(String status) {
        return switch (status) {
            case "DONE" -> "PAID";
            case "CANCELED", "PARTIAL_CANCELED" -> "CANCELLED";
            case "ABORTED", "EXPIRED" -> "FAILED";
            default -> throw new BusinessException(ErrorCode.INVALID_REQUEST, "지원하지 않는 토스 웹훅 상태입니다.");
        };
    }

    private String payloadHash(String transmissionId, PaymentDtos.TossWebhookRequest request) {
        String canonical = transmissionId
                + ":" + request.eventType()
                + ":" + request.data().paymentKey()
                + ":" + request.data().orderId()
                + ":" + request.data().status()
                + ":" + request.data().totalAmount();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(
                    canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("웹훅 본문 해시를 생성할 수 없습니다.", exception);
        }
    }
}
