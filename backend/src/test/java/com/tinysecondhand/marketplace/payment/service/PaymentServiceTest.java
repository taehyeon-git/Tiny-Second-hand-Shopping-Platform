package com.tinysecondhand.marketplace.payment.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.common.security.RateLimitService;
import com.tinysecondhand.marketplace.delivery.repository.DeliveryRepository;
import com.tinysecondhand.marketplace.notification.service.NotificationService;
import com.tinysecondhand.marketplace.payment.config.TossPaymentProperties;
import com.tinysecondhand.marketplace.payment.provider.PaymentProvider;
import com.tinysecondhand.marketplace.payment.repository.PaymentRepository;
import com.tinysecondhand.marketplace.payment.repository.RefundRepository;
import com.tinysecondhand.marketplace.product.entity.Product;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.product.entity.TradeMethod;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.entity.TradeTransaction;
import com.tinysecondhand.marketplace.trade.service.TradeService;
import com.tinysecondhand.marketplace.user.entity.User;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PaymentServiceTest {
    @Test
    void rejectsShippingPaymentUntilBuyerRegistersDeliveryAddress() {
        PaymentRepository payments = mock(PaymentRepository.class);
        PaymentProvider provider = mock(PaymentProvider.class);
        TradeService trades = mock(TradeService.class);
        RateLimitService limits = mock(RateLimitService.class);
        NotificationService notifications = mock(NotificationService.class);
        RefundRepository refunds = mock(RefundRepository.class);
        DeliveryRepository deliveries = mock(DeliveryRepository.class);
        PaymentTransactionService paymentTransactions = new PaymentTransactionService(
                payments, trades, notifications, refunds, deliveries);
        PaymentService service = service(paymentTransactions, provider, limits);

        TradeTransaction transaction = mock(TradeTransaction.class);
        User buyer = mock(User.class);
        Product product = mock(Product.class);
        when(payments.findByIdempotencyKey("payment-address-required-0001"))
                .thenReturn(Optional.empty());
        when(trades.requireLocked(42L)).thenReturn(transaction);
        when(transaction.getBuyer()).thenReturn(buyer);
        when(buyer.getId()).thenReturn(7L);
        when(transaction.getStatus()).thenReturn(TradeStatus.PAYMENT_PENDING);
        when(transaction.getProduct()).thenReturn(product);
        when(product.getSaleStatus()).thenReturn(SaleStatus.RESERVED);
        when(payments.findFirstByTransactionIdAndStatusInOrderByCreatedAtDesc(
                org.mockito.ArgumentMatchers.eq(42L), org.mockito.ArgumentMatchers.any()))
                .thenReturn(Optional.empty());
        when(transaction.getTradeMethod()).thenReturn(TradeMethod.SHIPPING);
        when(deliveries.existsByTransactionId(42L)).thenReturn(false);

        assertThatThrownBy(() -> service.pay(
                        42L, 7L, "payment-address-required-0001", 50_000L))
                .isInstanceOf(BusinessException.class)
                .satisfies(exception -> {
                    BusinessException businessException = (BusinessException) exception;
                    org.assertj.core.api.Assertions.assertThat(businessException.getErrorCode())
                            .isEqualTo(ErrorCode.INVALID_STATE);
                    org.assertj.core.api.Assertions.assertThat(businessException.getMessage())
                            .isEqualTo("배송지를 먼저 등록한 후 결제해 주세요.");
                });

        verify(deliveries).existsByTransactionId(42L);
        verify(provider, never()).createPayment(
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void persistsFailedStatusWhenProviderDeclines() {
        PaymentTransactionService transactions = mock(PaymentTransactionService.class);
        PaymentProvider provider = mock(PaymentProvider.class);
        RateLimitService limits = mock(RateLimitService.class);
        PaymentService service = service(transactions, provider, limits);
        when(provider.name()).thenReturn("MOCK");
        when(transactions.prepare(42L, 7L, "payment-provider-fail-0001", 50_000L, "MOCK"))
                .thenReturn(new PaymentTransactionService.PaymentPreparation(
                        false, 91L, 42L, 50_000L, null));
        when(provider.createPayment(42L, 50_000L, "payment-provider-fail-0001"))
                .thenReturn(new PaymentProvider.PaymentResult(false, null, "FAILED", "declined"));

        assertThatThrownBy(() -> service.pay(
                42L, 7L, "payment-provider-fail-0001", 50_000L))
                .isInstanceOf(BusinessException.class);

        verify(transactions).markFailed(91L, "declined");
    }

    private PaymentService service(
            PaymentTransactionService transactions,
            PaymentProvider provider,
            RateLimitService limits) {
        return new PaymentService(
                transactions,
                provider,
                limits,
                new TossPaymentProperties(),
                "http://localhost",
                "test-encryption-key-at-least-32-characters");
    }
}
