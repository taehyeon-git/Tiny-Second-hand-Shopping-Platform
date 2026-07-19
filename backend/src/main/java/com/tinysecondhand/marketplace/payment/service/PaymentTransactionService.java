package com.tinysecondhand.marketplace.payment.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.delivery.repository.DeliveryRepository;
import com.tinysecondhand.marketplace.notification.service.NotificationService;
import com.tinysecondhand.marketplace.payment.entity.Payment;
import com.tinysecondhand.marketplace.payment.entity.PaymentStatus;
import com.tinysecondhand.marketplace.payment.entity.Refund;
import com.tinysecondhand.marketplace.payment.repository.PaymentRepository;
import com.tinysecondhand.marketplace.payment.repository.RefundRepository;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.product.entity.TradeMethod;
import com.tinysecondhand.marketplace.trade.dto.TradeDtos;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.entity.TradeTransaction;
import com.tinysecondhand.marketplace.trade.service.TradeService;
import java.time.Instant;
import java.util.EnumSet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentTransactionService {
    private static final EnumSet<PaymentStatus> ACTIVE_PAYMENT_STATUSES = EnumSet.of(
            PaymentStatus.READY, PaymentStatus.IN_PROGRESS, PaymentStatus.PAID);

    private final PaymentRepository payments;
    private final TradeService trades;
    private final NotificationService notifications;
    private final RefundRepository refunds;
    private final DeliveryRepository deliveries;

    public PaymentTransactionService(
            PaymentRepository payments,
            TradeService trades,
            NotificationService notifications,
            RefundRepository refunds,
            DeliveryRepository deliveries) {
        this.payments = payments;
        this.trades = trades;
        this.notifications = notifications;
        this.refunds = refunds;
        this.deliveries = deliveries;
    }

    @Transactional
    public PaymentPreparation prepare(
            Long transactionId,
            Long buyerId,
            String idempotencyKey,
            Long clientAmount,
            String providerName) {
        var existing = payments.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            Payment payment = existing.get();
            if (!payment.getTransaction().getBuyer().getId().equals(buyerId)) {
                throw new BusinessException(ErrorCode.ACCESS_DENIED);
            }
            if (!payment.getTransaction().getId().equals(transactionId)) {
                throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE);
            }
            return PaymentPreparation.existing(map(payment));
        }

        TradeTransaction transaction = trades.requireLocked(transactionId);
        if (!transaction.getBuyer().getId().equals(buyerId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (transaction.getStatus() != TradeStatus.PAYMENT_PENDING) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_PROCESSED);
        }
        if (transaction.getProduct().getSaleStatus() != SaleStatus.RESERVED) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "예약된 상품만 결제할 수 있습니다.");
        }
        if (payments.findFirstByTransactionIdAndStatusInOrderByCreatedAtDesc(
                        transactionId, ACTIVE_PAYMENT_STATUSES).isPresent()) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_PROCESSED);
        }
        if (transaction.getTradeMethod() == TradeMethod.SHIPPING
                && !deliveries.existsByTransactionId(transactionId)) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "배송지를 먼저 등록한 후 결제해 주세요.");
        }
        long amount = transaction.getAgreedPrice();
        if (clientAmount != null && clientAmount != amount) {
            throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }
        Payment payment = payments.saveAndFlush(
                new Payment(transaction, providerName, idempotencyKey, amount));
        return PaymentPreparation.created(payment.getId(), transactionId, amount);
    }

    @Transactional
    public BrowserPaymentPreparation prepareBrowserPayment(
            Long transactionId,
            Long buyerId,
            String providerName,
            String providerOrderId,
            String idempotencyKey,
            Instant expiresAt) {
        TradeTransaction transaction = trades.requireLocked(transactionId);
        if (!transaction.getBuyer().getId().equals(buyerId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (transaction.getStatus() != TradeStatus.PAYMENT_PENDING) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_PROCESSED);
        }
        if (transaction.getProduct().getSaleStatus() != SaleStatus.RESERVED) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "예약된 상품만 결제할 수 있습니다.");
        }
        if (transaction.getTradeMethod() == TradeMethod.SHIPPING
                && !deliveries.existsByTransactionId(transactionId)) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "배송지를 먼저 등록한 후 결제해 주세요.");
        }

        var active = payments.findFirstByTransactionIdAndStatusInOrderByCreatedAtDesc(
                transactionId, ACTIVE_PAYMENT_STATUSES);
        if (active.isPresent()) {
            Payment payment = active.get();
            if (!providerName.equals(payment.getProvider())) {
                throw new BusinessException(ErrorCode.PAYMENT_ALREADY_PROCESSED);
            }
            if (payment.getStatus() == PaymentStatus.READY
                    && payment.getExpiresAt() != null
                    && !payment.getExpiresAt().isAfter(Instant.now())) {
                payment.markFailed("Payment authentication expired");
                payments.flush();
            } else if (payment.getStatus() == PaymentStatus.READY) {
                return browserPreparation(payment, transaction.getProduct().getTitle());
            } else {
                throw new BusinessException(ErrorCode.PAYMENT_ALREADY_PROCESSED);
            }
        }

        Payment payment = payments.saveAndFlush(new Payment(
                transaction,
                providerName,
                idempotencyKey,
                transaction.getAgreedPrice(),
                providerOrderId,
                "KRW",
                expiresAt));
        return browserPreparation(payment, transaction.getProduct().getTitle());
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public BrowserConfirmationPreparation beginBrowserConfirmation(
            String providerOrderId,
            String providerPaymentId,
            long clientAmount,
            Long buyerId,
            String providerName) {
        Payment payment = payments.findByProviderOrderIdForUpdate(providerOrderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        TradeTransaction transaction = trades.requireLocked(payment.getTransaction().getId());
        if (!transaction.getBuyer().getId().equals(buyerId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (!providerName.equals(payment.getProvider())) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "현재 결제 Provider와 주문이 일치하지 않습니다.");
        }
        if (payment.getAmount() != clientAmount) {
            throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }
        if (payment.getAmount() != transaction.getAgreedPrice()) {
            throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }
        if (payment.getStatus() == PaymentStatus.PAID) {
            if (!providerPaymentId.equals(payment.getProviderPaymentId())) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "결제 키가 저장된 승인 결과와 일치하지 않습니다.");
            }
            return BrowserConfirmationPreparation.existing(map(payment));
        }
        if (transaction.getStatus() != TradeStatus.PAYMENT_PENDING) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        if (payment.getStatus() == PaymentStatus.READY) {
            if (payment.getExpiresAt() != null && !payment.getExpiresAt().isAfter(Instant.now())) {
                payment.markFailed("Payment authentication expired");
                throw new BusinessException(ErrorCode.INVALID_STATE, "결제 인증 시간이 만료되었습니다.");
            }
            payment.markInProgress(providerPaymentId);
        } else if (payment.getStatus() == PaymentStatus.IN_PROGRESS) {
            if (!providerPaymentId.equals(payment.getProviderPaymentId())) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "동일 주문에 다른 결제 키를 사용할 수 없습니다.");
            }
        } else {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        return BrowserConfirmationPreparation.created(
                payment.getId(),
                transaction.getId(),
                payment.getProviderPaymentId(),
                payment.getProviderOrderId(),
                payment.getAmount(),
                payment.getIdempotencyKey() + "-confirm");
    }

    @Transactional
    public void markBrowserAuthenticationFailed(
            String providerOrderId,
            Long buyerId,
            String failureCode) {
        Payment payment = payments.findByProviderOrderIdForUpdate(providerOrderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!payment.getTransaction().getBuyer().getId().equals(buyerId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (payment.getStatus() == PaymentStatus.READY) {
            payment.markFailed("Toss authentication failed: " + failureCode);
            return;
        }
        if (payment.getStatus() != PaymentStatus.FAILED) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
    }

    @Transactional(readOnly = true)
    public PaymentSnapshot visiblePayment(Long paymentId, Long actorId, boolean admin) {
        Payment payment = payments.findById(paymentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!admin && !payment.getTransaction().isParty(actorId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return new PaymentSnapshot(
                payment.getId(),
                payment.getTransaction().getId(),
                payment.getProvider(),
                payment.getProviderPaymentId(),
                payment.getProviderOrderId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getPaidAt(),
                payment.getExpiresAt());
    }

    @Transactional(readOnly = true)
    public PaymentSnapshot paymentByProviderOrderId(String providerOrderId) {
        Payment payment = payments.findByProviderOrderId(providerOrderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        return new PaymentSnapshot(
                payment.getId(),
                payment.getTransaction().getId(),
                payment.getProvider(),
                payment.getProviderPaymentId(),
                payment.getProviderOrderId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getPaidAt(),
                payment.getExpiresAt());
    }

    @Transactional
    public void applyTossWebhookStatus(
            Long paymentId,
            String providerPaymentId,
            String providerOrderId,
            long amount,
            String remoteStatus) {
        Payment payment = requireLockedPayment(paymentId);
        TradeTransaction transaction = trades.requireLocked(payment.getTransaction().getId());
        if (!"TOSS_TEST".equals(payment.getProvider())
                || !providerPaymentId.equals(payment.getProviderPaymentId())
                || !providerOrderId.equals(payment.getProviderOrderId())) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "토스 결제 식별자가 일치하지 않습니다.");
        }
        if (payment.getAmount() != amount) {
            throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }
        switch (remoteStatus) {
            case "PAID" -> {
                if (payment.getStatus() == PaymentStatus.PAID) {
                    return;
                }
                if ((payment.getStatus() != PaymentStatus.READY
                        && payment.getStatus() != PaymentStatus.IN_PROGRESS)
                        || transaction.getStatus() != TradeStatus.PAYMENT_PENDING) {
                    throw new BusinessException(ErrorCode.INVALID_STATE);
                }
                payment.markPaid(providerPaymentId);
                trades.transition(transaction, TradeStatus.PAID, transaction.getBuyer(), "토스 결제 상태 재검증 완료");
                sendPaymentNotifications(transaction);
            }
            case "FAILED" -> {
                if (payment.getStatus() == PaymentStatus.FAILED) {
                    return;
                }
                if (payment.getStatus() != PaymentStatus.READY
                        && payment.getStatus() != PaymentStatus.IN_PROGRESS) {
                    throw new BusinessException(ErrorCode.INVALID_STATE);
                }
                payment.markFailed("Toss payment expired or aborted");
            }
            case "CANCELLED" -> {
                if (payment.getStatus() == PaymentStatus.CANCELLED
                        || payment.getStatus() == PaymentStatus.REFUNDED) {
                    return;
                }
                if (payment.getStatus() != PaymentStatus.READY
                        && payment.getStatus() != PaymentStatus.IN_PROGRESS) {
                    throw new BusinessException(ErrorCode.INVALID_STATE);
                }
                payment.markCancelled();
                if (transaction.getStatus() == TradeStatus.PAYMENT_PENDING) {
                    trades.transition(transaction, TradeStatus.CANCELLED, null, "토스 결제 취소 상태 재검증 완료");
                    if (transaction.getProduct().getSaleStatus() == SaleStatus.RESERVED) {
                        transaction.getProduct().changeSaleStatus(SaleStatus.ON_SALE);
                    }
                }
            }
            default -> throw new BusinessException(ErrorCode.INVALID_REQUEST, "지원하지 않는 토스 결제 상태입니다.");
        }
    }

    @Transactional
    public void markInProgress(Long paymentId, String providerPaymentId) {
        requireLockedPayment(paymentId).markInProgress(providerPaymentId);
    }

    @Transactional
    public void markFailed(Long paymentId, String reason) {
        Payment payment = requireLockedPayment(paymentId);
        if (payment.getStatus() != PaymentStatus.PAID
                && payment.getStatus() != PaymentStatus.REFUNDED) {
            payment.markFailed(reason == null ? "Provider failure" : reason);
        }
    }

    @Transactional
    public TradeDtos.PaymentResponse completePaid(
            Long paymentId, Long buyerId, String providerPaymentId) {
        Payment payment = requireLockedPayment(paymentId);
        TradeTransaction transaction = trades.requireLocked(payment.getTransaction().getId());
        if (!transaction.getBuyer().getId().equals(buyerId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (payment.getStatus() == PaymentStatus.PAID) {
            return map(payment);
        }
        if (payment.getStatus() != PaymentStatus.IN_PROGRESS
                || transaction.getStatus() != TradeStatus.PAYMENT_PENDING) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        payment.markPaid(providerPaymentId);
        trades.transition(transaction, TradeStatus.PAID, transaction.getBuyer(), "결제 완료");
        sendPaymentNotifications(transaction);
        return map(payment);
    }

    @Transactional
    public RefundPreparation prepareRefund(Long transactionId, Long actorId, String reason) {
        TradeTransaction transaction = trades.requireLockedParty(transactionId, actorId);
        if (transaction.getStatus() != TradeStatus.CANCEL_REQUESTED
                && transaction.getStatus() != TradeStatus.REFUND_REQUESTED
                && transaction.getStatus() != TradeStatus.DISPUTED) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        Payment payment = payments.findFirstByTransactionIdAndStatusOrderByCreatedAtDesc(
                        transactionId, PaymentStatus.PAID)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (refunds.existsByPaymentId(payment.getId())) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_PROCESSED, "이미 처리된 환불입니다.");
        }
        if (transaction.getStatus() == TradeStatus.CANCEL_REQUESTED) {
            trades.transition(transaction, TradeStatus.REFUND_REQUESTED, trades.requireUser(actorId), reason);
        }
        return new RefundPreparation(
                payment.getId(), transactionId, actorId,
                payment.getProviderPaymentId(), payment.getProviderOrderId(), payment.getAmount(), reason);
    }

    @Transactional
    public TradeDtos.PaymentResponse completeRefund(
            RefundPreparation preparation, String providerRefundId) {
        TradeTransaction transaction = trades.requireLockedParty(
                preparation.transactionId(), preparation.actorId());
        Payment payment = requireLockedPayment(preparation.paymentId());
        if (refunds.existsByPaymentId(payment.getId()) || payment.getStatus() == PaymentStatus.REFUNDED) {
            throw new BusinessException(ErrorCode.PAYMENT_ALREADY_PROCESSED, "이미 처리된 환불입니다.");
        }
        Refund refund = new Refund(payment, payment.getAmount(), preparation.reason());
        refund.markCompleted(providerRefundId);
        refunds.saveAndFlush(refund);
        payment.markRefunded();
        trades.transition(transaction, TradeStatus.REFUNDED, trades.requireUser(preparation.actorId()), preparation.reason());
        notifications.send(
                transaction.getBuyer().getId(),
                "REFUND_COMPLETED",
                "환불이 완료되었습니다.",
                preparation.reason(),
                "/transactions/" + transaction.getId());
        notifications.send(
                transaction.getSeller().getId(),
                "REFUND_COMPLETED",
                "거래의 환불이 완료되었습니다.",
                preparation.reason(),
                "/transactions/" + transaction.getId());
        if (transaction.getProduct().getSaleStatus() == SaleStatus.RESERVED) {
            transaction.getProduct().changeSaleStatus(SaleStatus.ON_SALE);
        }
        return map(payment);
    }

    @Transactional
    public CancellationPreparation prepareCancellation(
            Long transactionId, Long actorId, String reason) {
        TradeTransaction transaction = trades.requireLockedParty(transactionId, actorId);
        if (transaction.getStatus() != TradeStatus.DISPUTED) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        Payment payment = payments.findFirstByTransactionIdAndStatusOrderByCreatedAtDesc(
                        transactionId, PaymentStatus.PAID)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        return new CancellationPreparation(
                payment.getId(), transactionId, actorId,
                payment.getProviderPaymentId(), payment.getProviderOrderId(), reason);
    }

    @Transactional
    public TradeDtos.PaymentResponse completeCancellation(
            CancellationPreparation preparation) {
        TradeTransaction transaction = trades.requireLockedParty(
                preparation.transactionId(), preparation.actorId());
        Payment payment = requireLockedPayment(preparation.paymentId());
        if (transaction.getStatus() != TradeStatus.DISPUTED
                || payment.getStatus() != PaymentStatus.PAID) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        payment.markCancelled();
        trades.transition(transaction, TradeStatus.CANCELLED,
                trades.requireUser(preparation.actorId()), preparation.reason());
        if (transaction.getProduct().getSaleStatus() == SaleStatus.RESERVED) {
            transaction.getProduct().changeSaleStatus(SaleStatus.ON_SALE);
        }
        return map(payment);
    }

    @Transactional
    public void applyWebhook(Long paymentId, String eventType) {
        Payment payment = requireLockedPayment(paymentId);
        TradeTransaction transaction = trades.requireLocked(payment.getTransaction().getId());
        switch (eventType) {
            case "PAYMENT_CONFIRMED" -> {
                if (payment.getStatus() == PaymentStatus.PAID) {
                    return;
                }
                if ((payment.getStatus() != PaymentStatus.READY
                        && payment.getStatus() != PaymentStatus.IN_PROGRESS)
                        || transaction.getStatus() != TradeStatus.PAYMENT_PENDING) {
                    throw new BusinessException(ErrorCode.INVALID_STATE);
                }
                payment.markPaid(payment.getProviderPaymentId());
                trades.transition(transaction, TradeStatus.PAID, transaction.getBuyer(), "Mock 결제 Webhook 승인");
                sendPaymentNotifications(transaction);
            }
            case "PAYMENT_FAILED" -> {
                if (payment.getStatus() != PaymentStatus.READY
                        && payment.getStatus() != PaymentStatus.IN_PROGRESS) {
                    throw new BusinessException(ErrorCode.INVALID_STATE);
                }
                payment.markFailed("Mock 결제 Webhook 실패");
            }
            case "PAYMENT_CANCELLED" -> {
                if (payment.getStatus() != PaymentStatus.READY
                        && payment.getStatus() != PaymentStatus.IN_PROGRESS) {
                    throw new BusinessException(ErrorCode.INVALID_STATE);
                }
                payment.markCancelled();
                if (transaction.getStatus() == TradeStatus.PAYMENT_PENDING) {
                    trades.transition(transaction, TradeStatus.CANCELLED, null, "Mock 결제 Webhook 취소");
                    if (transaction.getProduct().getSaleStatus() == SaleStatus.RESERVED) {
                        transaction.getProduct().changeSaleStatus(SaleStatus.ON_SALE);
                    }
                }
            }
            case "PAYMENT_REFUNDED" -> {
                if (payment.getStatus() != PaymentStatus.PAID
                        || (transaction.getStatus() != TradeStatus.REFUND_REQUESTED
                            && transaction.getStatus() != TradeStatus.DISPUTED)) {
                    throw new BusinessException(ErrorCode.INVALID_STATE);
                }
                payment.markRefunded();
                trades.transition(transaction, TradeStatus.REFUNDED, null, "Mock 결제 Webhook 환불");
                if (transaction.getProduct().getSaleStatus() == SaleStatus.RESERVED) {
                    transaction.getProduct().changeSaleStatus(SaleStatus.ON_SALE);
                }
            }
            default -> throw new BusinessException(ErrorCode.INVALID_REQUEST, "지원하지 않는 결제 이벤트입니다.");
        }
    }

    private Payment requireLockedPayment(Long paymentId) {
        return payments.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private void sendPaymentNotifications(TradeTransaction transaction) {
        notifications.send(
                transaction.getBuyer().getId(),
                "PAYMENT_COMPLETED",
                "결제가 완료되었습니다.",
                "판매자가 거래를 준비하고 있습니다.",
                "/transactions/" + transaction.getId());
        notifications.send(
                transaction.getSeller().getId(),
                "PAYMENT_COMPLETED",
                "구매자의 결제가 완료되었습니다.",
                "배송 또는 직거래를 준비해 주세요.",
                "/transactions/" + transaction.getId());
    }

    private TradeDtos.PaymentResponse map(Payment payment) {
        return new TradeDtos.PaymentResponse(
                payment.getId(),
                payment.getTransaction().getId(),
                payment.getProvider(),
                payment.getProviderPaymentId(),
                payment.getAmount(),
                payment.getStatus().name(),
                payment.getPaidAt());
    }

    private BrowserPaymentPreparation browserPreparation(Payment payment, String orderName) {
        return new BrowserPaymentPreparation(
                payment.getId(),
                payment.getTransaction().getId(),
                payment.getProviderOrderId(),
                orderName,
                payment.getAmount(),
                payment.getCurrency(),
                payment.getExpiresAt());
    }

    public record PaymentPreparation(
            boolean existing,
            Long paymentId,
            Long transactionId,
            long amount,
            TradeDtos.PaymentResponse response) {
        static PaymentPreparation existing(TradeDtos.PaymentResponse response) {
            return new PaymentPreparation(true, response.id(), response.transactionId(), response.amount(), response);
        }

        static PaymentPreparation created(Long paymentId, Long transactionId, long amount) {
            return new PaymentPreparation(false, paymentId, transactionId, amount, null);
        }
    }

    public record RefundPreparation(
            Long paymentId,
            Long transactionId,
            Long actorId,
            String providerPaymentId,
            String providerOrderId,
            long amount,
            String reason) {}

    public record CancellationPreparation(
            Long paymentId,
            Long transactionId,
            Long actorId,
            String providerPaymentId,
            String providerOrderId,
            String reason) {}

    public record BrowserPaymentPreparation(
            Long paymentId,
            Long transactionId,
            String providerOrderId,
            String orderName,
            long amount,
            String currency,
            Instant expiresAt) {}

    public record BrowserConfirmationPreparation(
            boolean existing,
            Long paymentId,
            Long transactionId,
            String providerPaymentId,
            String providerOrderId,
            long amount,
            String idempotencyKey,
            TradeDtos.PaymentResponse response) {
        static BrowserConfirmationPreparation existing(TradeDtos.PaymentResponse response) {
            return new BrowserConfirmationPreparation(
                    true,
                    response.id(),
                    response.transactionId(),
                    response.providerPaymentId(),
                    null,
                    response.amount(),
                    null,
                    response);
        }

        static BrowserConfirmationPreparation created(
                Long paymentId,
                Long transactionId,
                String providerPaymentId,
                String providerOrderId,
                long amount,
                String idempotencyKey) {
            return new BrowserConfirmationPreparation(
                    false,
                    paymentId,
                    transactionId,
                    providerPaymentId,
                    providerOrderId,
                    amount,
                    idempotencyKey,
                    null);
        }
    }

    public record PaymentSnapshot(
            Long id,
            Long transactionId,
            String provider,
            String providerPaymentId,
            String providerOrderId,
            long amount,
            String currency,
            PaymentStatus status,
            Instant paidAt,
            Instant expiresAt) {}
}
