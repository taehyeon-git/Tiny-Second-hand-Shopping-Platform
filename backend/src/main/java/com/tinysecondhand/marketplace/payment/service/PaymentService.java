package com.tinysecondhand.marketplace.payment.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.common.security.RateLimitService;
import com.tinysecondhand.marketplace.delivery.repository.DeliveryRepository;
import com.tinysecondhand.marketplace.payment.entity.Payment;
import com.tinysecondhand.marketplace.payment.entity.PaymentStatus;
import com.tinysecondhand.marketplace.payment.entity.Refund;
import com.tinysecondhand.marketplace.payment.provider.PaymentProvider;
import com.tinysecondhand.marketplace.payment.repository.PaymentRepository;
import com.tinysecondhand.marketplace.payment.repository.RefundRepository;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.notification.service.NotificationService;
import com.tinysecondhand.marketplace.product.entity.TradeMethod;
import com.tinysecondhand.marketplace.trade.dto.TradeDtos;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.entity.TradeTransaction;
import com.tinysecondhand.marketplace.trade.service.TradeService;
import java.time.Duration;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {
    private final PaymentRepository payments;
    private final PaymentProvider provider;
    private final TradeService trades;
    private final RateLimitService limits;
    private final NotificationService notifications;
    private final RefundRepository refunds;
    private final DeliveryRepository deliveries;

    public PaymentService(
            PaymentRepository payments,
            PaymentProvider provider,
            TradeService trades,
            RateLimitService limits,
            NotificationService notifications,
            RefundRepository refunds,
            DeliveryRepository deliveries) {
        this.payments = payments;
        this.provider = provider;
        this.trades = trades;
        this.limits = limits;
        this.notifications = notifications;
        this.refunds = refunds;
        this.deliveries = deliveries;
    }

    @Transactional
    public TradeDtos.PaymentResponse pay(
            Long transactionId, Long buyerId, String idempotencyKey, Long clientAmount) {
        if (idempotencyKey == null || !idempotencyKey.matches("[A-Za-z0-9_-]{16,100}")) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "유효한 Idempotency-Key가 필요합니다.");
        }
        limits.check("payment", buyerId.toString(), 10, Duration.ofMinutes(10));
        Optional<Payment> existing = payments.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            Payment payment = existing.get();
            if (!payment.getTransaction().getId().equals(transactionId)) {
                throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE);
            }
            return map(payment);
        }
        TradeTransaction transaction = trades.requireLocked(transactionId);
        if (!transaction.getBuyer().getId().equals(buyerId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (transaction.getStatus() != TradeStatus.PAYMENT_PENDING) {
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
        Payment payment = payments.save(new Payment(transaction, provider.name(), idempotencyKey, amount));
        PaymentProvider.PaymentResult created = provider.createPayment(transactionId, amount, idempotencyKey);
        PaymentProvider.PaymentResult confirmed = provider.confirmPayment(created.providerPaymentId(), amount);
        if (!created.success() || !confirmed.success() || !"PAID".equals(confirmed.status())) {
            payment.markFailed(confirmed.message());
            throw new BusinessException(ErrorCode.INVALID_STATE, "결제 승인에 실패했습니다.");
        }
        payment.markPaid(confirmed.providerPaymentId());
        trades.transition(transaction, TradeStatus.PAID, transaction.getBuyer(), "결제 완료");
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
        return map(payment);
    }

    @Transactional
    public TradeDtos.PaymentResponse refund(Long transactionId, Long actorId, String reason) {
        TradeTransaction transaction = trades.requireLockedParty(transactionId, actorId);
        if (transaction.getStatus() != TradeStatus.CANCEL_REQUESTED
                && transaction.getStatus() != TradeStatus.REFUND_REQUESTED
                && transaction.getStatus() != TradeStatus.DISPUTED) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        Payment payment = payments.findFirstByTransactionIdAndStatusOrderByCreatedAtDesc(
                        transactionId, PaymentStatus.PAID)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (transaction.getStatus() == TradeStatus.CANCEL_REQUESTED) {
            trades.transition(transaction, TradeStatus.REFUND_REQUESTED, trades.requireUser(actorId), reason);
        }
        PaymentProvider.PaymentResult result = provider.refundPayment(
                payment.getProviderPaymentId(), payment.getAmount(), reason);
        if (!result.success()) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "환불 처리에 실패했습니다.");
        }
        Refund refund = new Refund(payment, payment.getAmount(), reason);
        refund.markCompleted(result.providerPaymentId());
        refunds.save(refund);
        payment.markRefunded();
        trades.transition(transaction, TradeStatus.REFUNDED, trades.requireUser(actorId), reason);
        notifications.send(
                transaction.getBuyer().getId(),
                "REFUND_COMPLETED",
                "환불이 완료되었습니다.",
                reason,
                "/transactions/" + transaction.getId());
        if (transaction.getProduct().getSaleStatus() == SaleStatus.RESERVED) {
            transaction.getProduct().changeSaleStatus(SaleStatus.ON_SALE);
        }
        return map(payment);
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
}
