package com.tinysecondhand.marketplace.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.payment.dto.PaymentWebhookDtos;
import com.tinysecondhand.marketplace.payment.entity.Payment;
import com.tinysecondhand.marketplace.payment.entity.PaymentEvent;
import com.tinysecondhand.marketplace.payment.repository.PaymentEventRepository;
import com.tinysecondhand.marketplace.payment.repository.PaymentRepository;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PaymentWebhookServiceTest {
    private static final String SECRET = "webhook-test-secret";

    @Test
    void verifiesSignatureAndProcessesDuplicateProviderEventOnlyOnce() throws Exception {
        PaymentRepository payments = mock(PaymentRepository.class);
        PaymentEventRepository events = mock(PaymentEventRepository.class);
        PaymentTransactionService transactions = mock(PaymentTransactionService.class);
        Payment payment = mock(Payment.class);
        PaymentWebhookService service = new PaymentWebhookService(payments, events, transactions, SECRET);
        PaymentWebhookDtos.Request request =
                new PaymentWebhookDtos.Request(
                        "evt_duplicate_001", 42L, "provider_42", 7L, 50_000L, "PAYMENT_CONFIRMED");
        String signature = sign("evt_duplicate_001:42:provider_42:7:50000:PAYMENT_CONFIRMED");

        when(events.findByProviderEventId(request.providerEventId())).thenReturn(Optional.empty());
        when(payments.findById(42L)).thenReturn(Optional.of(payment));
        when(payment.getId()).thenReturn(42L);
        when(payment.getProvider()).thenReturn("MOCK");
        when(payment.getProviderPaymentId()).thenReturn("provider_42");
        when(payment.getAmount()).thenReturn(50_000L);
        com.tinysecondhand.marketplace.trade.entity.TradeTransaction trade =
                mock(com.tinysecondhand.marketplace.trade.entity.TradeTransaction.class);
        when(payment.getTransaction()).thenReturn(trade);
        when(trade.getId()).thenReturn(7L);
        PaymentWebhookDtos.Response first = service.receive(request, signature);

        ArgumentCaptor<PaymentEvent> captor = ArgumentCaptor.forClass(PaymentEvent.class);
        verify(events).saveAndFlush(captor.capture());
        verify(transactions).applyWebhook(42L, "PAYMENT_CONFIRMED");
        PaymentEvent stored = captor.getValue();
        assertThat(first.duplicate()).isFalse();
        assertThat(stored.isSignatureValid()).isTrue();
        assertThat(stored.getProcessedAt()).isNotNull();

        when(events.findByProviderEventId(request.providerEventId())).thenReturn(Optional.of(stored));
        PaymentWebhookDtos.Response repeated = service.receive(request, signature);
        assertThat(repeated.duplicate()).isTrue();
    }

    @Test
    void rejectsInvalidSignatureBeforeLookingUpPayment() {
        PaymentRepository payments = mock(PaymentRepository.class);
        PaymentEventRepository events = mock(PaymentEventRepository.class);
        PaymentTransactionService transactions = mock(PaymentTransactionService.class);
        PaymentWebhookService service = new PaymentWebhookService(payments, events, transactions, SECRET);
        PaymentWebhookDtos.Request request =
                new PaymentWebhookDtos.Request(
                        "evt_invalid_001", 42L, "provider_42", 7L, 50_000L, "PAYMENT_CONFIRMED");

        assertThatThrownBy(() -> service.receive(request, "invalid"))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @Test
    void rejectsMismatchedProviderIdAndAmount() throws Exception {
        PaymentRepository payments = mock(PaymentRepository.class);
        PaymentEventRepository events = mock(PaymentEventRepository.class);
        PaymentTransactionService transactions = mock(PaymentTransactionService.class);
        Payment payment = mock(Payment.class);
        PaymentWebhookService service = new PaymentWebhookService(payments, events, transactions, SECRET);
        PaymentWebhookDtos.Request request = new PaymentWebhookDtos.Request(
                "evt_mismatch_001", 42L, "provider_wrong", 7L, 51_000L, "PAYMENT_CONFIRMED");
        when(events.findByProviderEventId(request.providerEventId())).thenReturn(Optional.empty());
        when(payments.findById(42L)).thenReturn(Optional.of(payment));
        when(payment.getProvider()).thenReturn("MOCK");
        when(payment.getProviderPaymentId()).thenReturn("provider_42");

        assertThatThrownBy(() -> service.receive(
                request, sign("evt_mismatch_001:42:provider_wrong:7:51000:PAYMENT_CONFIRMED")))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    private String sign(String canonical) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
    }
}
