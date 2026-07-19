package com.tinysecondhand.marketplace.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.common.security.RateLimitService;
import com.tinysecondhand.marketplace.payment.config.TossPaymentProperties;
import com.tinysecondhand.marketplace.payment.dto.PaymentDtos;
import com.tinysecondhand.marketplace.payment.provider.PaymentProvider;
import com.tinysecondhand.marketplace.payment.provider.PaymentProviderException;
import com.tinysecondhand.marketplace.trade.dto.TradeDtos;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TossPaymentServiceTest {
    private PaymentTransactionService transactions;
    private PaymentProvider provider;
    private PaymentService service;

    @BeforeEach
    void setUp() {
        transactions = mock(PaymentTransactionService.class);
        provider = mock(PaymentProvider.class);
        RateLimitService limits = mock(RateLimitService.class);
        TossPaymentProperties properties = new TossPaymentProperties();
        properties.setClientKey("test_ck_frontend-key");
        properties.setSecretKey("test_sk_backend-key");
        when(provider.name()).thenReturn("TOSS_TEST");
        when(provider.requiresBrowserAuthentication()).thenReturn(true);
        service = new PaymentService(
                transactions,
                provider,
                limits,
                properties,
                "http://localhost",
                "test-encryption-key-at-least-32-characters");
    }

    @Test
    void preparesServerOwnedOrderAmountAndOpaqueCustomerKey() {
        when(transactions.prepareBrowserPayment(
                anyLong(), anyLong(), anyString(), anyString(), anyString(), any(Instant.class)))
                .thenAnswer(invocation -> new PaymentTransactionService.BrowserPaymentPreparation(
                        91L,
                        invocation.getArgument(0),
                        invocation.getArgument(3),
                        "중고 테스트 상품",
                        50_000L,
                        "KRW",
                        invocation.getArgument(5)));

        PaymentDtos.TossPrepareResponse prepared = service.prepareToss(42L, 7L);

        assertThat(prepared.transactionId()).isEqualTo(42L);
        assertThat(prepared.amount()).isEqualTo(50_000L);
        assertThat(prepared.orderId()).matches("TINY-[A-Za-z0-9_-]{36}");
        assertThat(prepared.customerKey()).startsWith("TINY_").hasSize(37).isNotEqualTo("7");
        assertThat(prepared.successUrl()).startsWith("http://localhost/payment/toss/success?");
        assertThat(prepared.failUrl()).startsWith("http://localhost/payment/toss/fail?");
        assertThat(prepared.clientKey()).isEqualTo("test_ck_frontend-key");
    }

    @Test
    void rejectsTamperedAmountBeforeCallingProvider() {
        when(transactions.beginBrowserConfirmation(
                "TINY-order_123", "payment_key_123", 100L, 7L, "TOSS_TEST"))
                .thenThrow(new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH));

        assertThatThrownBy(() -> service.confirmToss(
                7L, "payment_key_123", "TINY-order_123", 100L))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        verify(provider, never()).confirmPayment(anyString(), anyString(), anyLong(), anyString());
    }

    @Test
    void returnsStoredPaidResultForSequentialConfirmationRetry() {
        TradeDtos.PaymentResponse paid = new TradeDtos.PaymentResponse(
                91L, 42L, "TOSS_TEST", "payment_key_123", 50_000L, "PAID", Instant.now());
        when(transactions.beginBrowserConfirmation(
                "TINY-order_123", "payment_key_123", 50_000L, 7L, "TOSS_TEST"))
                .thenReturn(new PaymentTransactionService.BrowserConfirmationPreparation(
                        true, 91L, 42L, "payment_key_123", null, 50_000L, null, paid));

        assertThat(service.confirmToss(
                7L, "payment_key_123", "TINY-order_123", 50_000L)).isSameAs(paid);
        verify(provider, never()).confirmPayment(anyString(), anyString(), anyLong(), anyString());
    }

    @Test
    void keepsIndeterminateProviderFailureInProgressForSafeRetry() {
        when(transactions.beginBrowserConfirmation(
                "TINY-order_123", "payment_key_123", 50_000L, 7L, "TOSS_TEST"))
                .thenReturn(new PaymentTransactionService.BrowserConfirmationPreparation(
                        false, 91L, 42L, "payment_key_123", "TINY-order_123",
                        50_000L, "confirm-idempotency-123", null));
        when(provider.confirmPayment(
                "payment_key_123", "TINY-order_123", 50_000L, "confirm-idempotency-123"))
                .thenThrow(new PaymentProviderException("timeout", true));

        assertThatThrownBy(() -> service.confirmToss(
                7L, "payment_key_123", "TINY-order_123", 50_000L))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.SERVICE_UNAVAILABLE);
        verify(transactions, never()).markFailed(91L, "Provider confirmation rejected");
    }
}
