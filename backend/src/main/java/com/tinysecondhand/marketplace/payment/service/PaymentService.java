package com.tinysecondhand.marketplace.payment.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.common.security.RateLimitService;
import com.tinysecondhand.marketplace.common.security.UserPrincipal;
import com.tinysecondhand.marketplace.payment.config.TossPaymentProperties;
import com.tinysecondhand.marketplace.payment.dto.PaymentDtos;
import com.tinysecondhand.marketplace.payment.provider.PaymentProvider;
import com.tinysecondhand.marketplace.payment.provider.PaymentProviderException;
import com.tinysecondhand.marketplace.trade.dto.TradeDtos;
import com.tinysecondhand.marketplace.user.entity.UserRole;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class PaymentService {
    private static final Object[] IDEMPOTENCY_LOCKS = createLocks(64);

    private final PaymentTransactionService transactions;
    private final PaymentProvider provider;
    private final RateLimitService limits;
    private final TossPaymentProperties toss;
    private final String publicUrl;
    private final byte[] customerKeySecret;

    public PaymentService(
            PaymentTransactionService transactions,
            PaymentProvider provider,
            RateLimitService limits,
            TossPaymentProperties toss,
            @Value("${app.public-url:http://localhost:5173}") String publicUrl,
            @Value("${app.encryption-key}") String encryptionKey) {
        this.transactions = transactions;
        this.provider = provider;
        this.limits = limits;
        this.toss = toss;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
        this.customerKeySecret = encryptionKey.getBytes(StandardCharsets.UTF_8);
    }

    public TradeDtos.PaymentResponse pay(
            Long transactionId, Long buyerId, String idempotencyKey, Long clientAmount) {
        if (provider.requiresBrowserAuthentication()) {
            throw new BusinessException(
                    ErrorCode.INVALID_STATE,
                    "토스페이먼츠 결제는 결제창 인증 후 승인해야 합니다.");
        }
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

    public PaymentDtos.ProviderConfigResponse providerConfig() {
        boolean tossTest = provider.requiresBrowserAuthentication();
        return new PaymentDtos.ProviderConfigResponse(
                tossTest ? "toss-test" : "mock",
                true,
                tossTest ? toss.getClientKey() : null);
    }

    public PaymentDtos.TossPrepareResponse prepareToss(Long transactionId, Long buyerId) {
        requireTossProvider();
        limits.check("toss-payment-prepare", buyerId.toString(), 10, Duration.ofMinutes(10));
        synchronized (lockFor("toss-prepare:" + transactionId)) {
            Instant expiresAt = Instant.now().plus(toss.getOrderExpiresIn());
            String orderId = "TINY-" + UUID.randomUUID();
            String idempotencyKey = UUID.randomUUID().toString();
            PaymentTransactionService.BrowserPaymentPreparation preparation =
                    transactions.prepareBrowserPayment(
                            transactionId,
                            buyerId,
                            provider.name(),
                            orderId,
                            idempotencyKey,
                            expiresAt);
            String orderName = preparation.orderName();
            if (orderName.length() > 100) {
                orderName = orderName.substring(0, 100);
            }
            return new PaymentDtos.TossPrepareResponse(
                    preparation.paymentId(),
                    preparation.transactionId(),
                    toss.getClientKey(),
                    customerKey(buyerId),
                    preparation.providerOrderId(),
                    orderName,
                    preparation.amount(),
                    preparation.currency(),
                    callbackUrl("success", preparation.transactionId()),
                    callbackUrl("fail", preparation.transactionId()),
                    preparation.expiresAt());
        }
    }

    public TradeDtos.PaymentResponse confirmToss(
            Long buyerId,
            String paymentKey,
            String orderId,
            long clientAmount) {
        requireTossProvider();
        limits.check("toss-payment-confirm", buyerId.toString(), 15, Duration.ofMinutes(10));
        synchronized (lockFor("toss-confirm:" + orderId)) {
            PaymentTransactionService.BrowserConfirmationPreparation preparation =
                    transactions.beginBrowserConfirmation(
                            orderId,
                            paymentKey,
                            clientAmount,
                            buyerId,
                            provider.name());
            if (preparation.existing()) {
                return preparation.response();
            }
            try {
                PaymentProvider.PaymentResult confirmed = provider.confirmPayment(
                        preparation.providerPaymentId(),
                        preparation.providerOrderId(),
                        preparation.amount(),
                        preparation.idempotencyKey());
                if (!successful(confirmed)
                        || !"PAID".equals(confirmed.status())
                        || !preparation.providerPaymentId().equals(confirmed.providerPaymentId())
                        || !preparation.providerOrderId().equals(confirmed.providerOrderId())
                        || !Long.valueOf(preparation.amount()).equals(confirmed.totalAmount())) {
                    transactions.markFailed(preparation.paymentId(), "Provider confirmation mismatch");
                    throw new BusinessException(ErrorCode.INVALID_STATE, "결제 승인 결과를 검증하지 못했습니다.");
                }
                return transactions.completePaid(
                        preparation.paymentId(), buyerId, confirmed.providerPaymentId());
            } catch (PaymentProviderException exception) {
                if (!exception.isIndeterminate()) {
                    transactions.markFailed(preparation.paymentId(), "Provider confirmation rejected");
                    throw new BusinessException(ErrorCode.INVALID_STATE, "토스페이먼츠 결제 승인이 거절되었습니다.");
                }
                throw new BusinessException(
                        ErrorCode.SERVICE_UNAVAILABLE,
                        "결제 상태 확인이 지연되고 있습니다. 같은 결제 결과 화면에서 다시 확인해 주세요.");
            }
        }
    }

    public void failTossAuthentication(Long buyerId, String orderId, String code) {
        requireTossProvider();
        transactions.markBrowserAuthenticationFailed(orderId, buyerId, code);
    }

    public PaymentDtos.PaymentStatusResponse paymentStatus(Long paymentId, UserPrincipal actor) {
        PaymentTransactionService.PaymentSnapshot payment = transactions.visiblePayment(
                paymentId, actor.id(), actor.role() == UserRole.ADMIN);
        String providerStatus = null;
        if (provider.name().equals(payment.provider()) && payment.providerPaymentId() != null) {
            try {
                PaymentProvider.PaymentResult remote = provider.getPaymentStatus(payment.providerPaymentId());
                if (remote.success()
                        && payment.providerOrderId() != null
                        && payment.providerOrderId().equals(remote.providerOrderId())
                        && Long.valueOf(payment.amount()).equals(remote.totalAmount())) {
                    providerStatus = remote.status();
                } else {
                    providerStatus = "MISMATCH";
                }
            } catch (PaymentProviderException exception) {
                providerStatus = "UNAVAILABLE";
            }
        }
        return new PaymentDtos.PaymentStatusResponse(
                payment.id(),
                payment.transactionId(),
                payment.provider(),
                payment.providerPaymentId(),
                payment.providerOrderId(),
                payment.amount(),
                payment.currency(),
                payment.status().name(),
                providerStatus,
                payment.paidAt(),
                payment.expiresAt());
    }

    public TradeDtos.PaymentResponse refund(Long transactionId, Long actorId, String reason) {
        synchronized (lockFor("refund-transaction:" + transactionId)) {
            PaymentTransactionService.RefundPreparation preparation =
                    transactions.prepareRefund(transactionId, actorId, reason);
            PaymentProvider.PaymentResult result = provider.refundPayment(
                    preparation.providerPaymentId(), preparation.amount(), reason);
            if (!successful(result)
                    || !"REFUNDED".equals(result.status())
                    || (preparation.providerOrderId() != null
                        && !preparation.providerOrderId().equals(result.providerOrderId()))) {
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
            if (!successful(result)
                    || !"CANCELLED".equals(result.status())
                    || (preparation.providerOrderId() != null
                        && !preparation.providerOrderId().equals(result.providerOrderId()))) {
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

    private void requireTossProvider() {
        if (!provider.requiresBrowserAuthentication() || !"TOSS_TEST".equals(provider.name())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "현재 결제 Provider는 토스 테스트 모드가 아닙니다.");
        }
    }

    private String callbackUrl(String result, Long transactionId) {
        String configured = "success".equals(result) ? toss.getSuccessUrl() : toss.getFailUrl();
        String base = configured == null || configured.isBlank()
                ? publicUrl + "/payment/toss/" + result
                : configured;
        return base + (base.contains("?") ? "&" : "?") + "transactionId=" + transactionId;
    }

    private String customerKey(Long buyerId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(customerKeySecret, "HmacSHA256"));
            String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(
                    mac.doFinal(("toss-customer:" + buyerId).getBytes(StandardCharsets.UTF_8)));
            return "TINY_" + encoded.substring(0, 32);
        } catch (Exception exception) {
            throw new IllegalStateException("결제 고객 키를 생성할 수 없습니다.", exception);
        }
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
