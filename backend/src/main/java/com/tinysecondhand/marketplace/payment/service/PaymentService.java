package com.tinysecondhand.marketplace.payment.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.common.security.RateLimitService;
import com.tinysecondhand.marketplace.payment.provider.PaymentProvider;
import com.tinysecondhand.marketplace.trade.dto.TradeDtos;
import java.time.Duration;
import org.springframework.stereotype.Service;

@Service
public class PaymentService {
    private static final Object[] IDEMPOTENCY_LOCKS = createLocks(64);

    private final PaymentTransactionService transactions;
    private final PaymentProvider provider;
    private final RateLimitService limits;

    public PaymentService(
            PaymentTransactionService transactions,
            PaymentProvider provider,
            RateLimitService limits) {
        this.transactions = transactions;
        this.provider = provider;
        this.limits = limits;
    }

    public TradeDtos.PaymentResponse pay(
            Long transactionId, Long buyerId, String idempotencyKey, Long clientAmount) {
        if (idempotencyKey == null || !idempotencyKey.matches("[A-Za-z0-9_-]{16,100}")) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "유효한 Idempotency-Key가 필요합니다.");
        }
        limits.check("payment", buyerId.toString(), 10, Duration.ofMinutes(10));
        synchronized (lockFor("pay:" + idempotencyKey)) {
            PaymentTransactionService.PaymentPreparation preparation = transactions.prepare(
                    transactionId, buyerId, idempotencyKey, clientAmount, provider.name());
            if (preparation.existing()) {
                return preparation.response();
            }
            try {
                PaymentProvider.PaymentResult created = provider.createPayment(
                        transactionId, preparation.amount(), idempotencyKey);
                if (!successful(created) || created.providerPaymentId() == null) {
                    return fail(preparation.paymentId(), created == null ? null : created.message());
                }
                transactions.markInProgress(preparation.paymentId(), created.providerPaymentId());
                PaymentProvider.PaymentResult confirmed = provider.confirmPayment(
                        created.providerPaymentId(), preparation.amount());
                if (!successful(confirmed) || !"PAID".equals(confirmed.status())
                        || !created.providerPaymentId().equals(confirmed.providerPaymentId())) {
                    return fail(preparation.paymentId(), confirmed == null ? null : confirmed.message());
                }
                return transactions.completePaid(
                        preparation.paymentId(), buyerId, confirmed.providerPaymentId());
            } catch (BusinessException exception) {
                throw exception;
            } catch (RuntimeException providerFailure) {
                transactions.markFailed(preparation.paymentId(), "Provider exception");
                throw new BusinessException(ErrorCode.INVALID_STATE, "결제 승인에 실패했습니다.");
            }
        }
    }

    public TradeDtos.PaymentResponse refund(Long transactionId, Long actorId, String reason) {
        synchronized (lockFor("refund-transaction:" + transactionId)) {
            PaymentTransactionService.RefundPreparation preparation =
                    transactions.prepareRefund(transactionId, actorId, reason);
            PaymentProvider.PaymentResult result = provider.refundPayment(
                    preparation.providerPaymentId(), preparation.amount(), reason);
            if (!successful(result) || !"REFUNDED".equals(result.status())) {
                throw new BusinessException(ErrorCode.INVALID_STATE, "환불 처리에 실패했습니다.");
            }
            return transactions.completeRefund(preparation, result.providerPaymentId());
        }
    }

    public TradeDtos.PaymentResponse cancelDisputed(
            Long transactionId, Long actorId, String reason) {
        synchronized (lockFor("cancel-transaction:" + transactionId)) {
            PaymentTransactionService.CancellationPreparation preparation =
                    transactions.prepareCancellation(transactionId, actorId, reason);
            PaymentProvider.PaymentResult result = provider.cancelPayment(
                    preparation.providerPaymentId(), reason);
            if (!successful(result) || !"CANCELLED".equals(result.status())) {
                throw new BusinessException(ErrorCode.INVALID_STATE, "결제 취소 처리에 실패했습니다.");
            }
            return transactions.completeCancellation(preparation);
        }
    }

    private TradeDtos.PaymentResponse fail(Long paymentId, String reason) {
        transactions.markFailed(paymentId, reason);
        throw new BusinessException(ErrorCode.INVALID_STATE, "결제 승인에 실패했습니다.");
    }

    private boolean successful(PaymentProvider.PaymentResult result) {
        return result != null && result.success();
    }

    private Object lockFor(String value) {
        int index = Math.floorMod(value.hashCode(), IDEMPOTENCY_LOCKS.length);
        return IDEMPOTENCY_LOCKS[index];
    }

    private static Object[] createLocks(int count) {
        Object[] locks = new Object[count];
        for (int index = 0; index < count; index++) {
            locks[index] = new Object();
        }
        return locks;
    }
}
