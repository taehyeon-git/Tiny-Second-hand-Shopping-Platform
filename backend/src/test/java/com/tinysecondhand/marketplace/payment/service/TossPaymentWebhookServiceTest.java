package com.tinysecondhand.marketplace.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.payment.dto.PaymentDtos;
import com.tinysecondhand.marketplace.payment.entity.PaymentStatus;
import com.tinysecondhand.marketplace.payment.entity.PaymentEvent;
import com.tinysecondhand.marketplace.payment.provider.PaymentProvider;
import com.tinysecondhand.marketplace.payment.repository.PaymentEventRepository;
import com.tinysecondhand.marketplace.payment.repository.PaymentRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TossPaymentWebhookServiceTest {
    private static final String TRANSMISSION_ID = "transmission_12345";
    private static final String PAYMENT_KEY = "payment_key_123";
    private static final String ORDER_ID = "TINY-order_123";
    private static final long AMOUNT = 50_000L;

    private PaymentProvider provider;
    private PaymentTransactionService transactions;
    private TossWebhookPersistenceService persistence;
    private TossPaymentWebhookService service;

    @BeforeEach
    void setUp() {
        provider = mock(PaymentProvider.class);
        transactions = mock(PaymentTransactionService.class);
        persistence = mock(TossWebhookPersistenceService.class);
        service = new TossPaymentWebhookService(provider, transactions, persistence);
        when(provider.name()).thenReturn("TOSS_TEST");
        when(transactions.paymentByProviderOrderId(ORDER_ID)).thenReturn(
                new PaymentTransactionService.PaymentSnapshot(
                        91L, 42L, "TOSS_TEST", PAYMENT_KEY, ORDER_ID,
                        AMOUNT, "KRW", PaymentStatus.PAID, Instant.now(), Instant.now()));
    }

    @Test
    void reQueriesProviderBeforePersistingPaymentStatusWebhook() {
        PaymentDtos.TossWebhookRequest request = request("DONE");
        when(provider.getPaymentStatus(PAYMENT_KEY)).thenReturn(new PaymentProvider.PaymentResult(
                true, PAYMENT_KEY, "PAID", null, ORDER_ID, AMOUNT));
        when(persistence.record(eq(TRANSMISSION_ID), anyString(), eq(request), eq("PAID")))
                .thenReturn(new PaymentDtos.TossWebhookResponse(
                        TRANSMISSION_ID, false, Instant.now()));

        PaymentDtos.TossWebhookResponse response = service.receive(TRANSMISSION_ID, request);

        assertThat(response.duplicate()).isFalse();
        verify(provider).getPaymentStatus(PAYMENT_KEY);
        verify(persistence).record(eq(TRANSMISSION_ID), anyString(), eq(request), eq("PAID"));
    }

    @Test
    void rejectsWebhookWhenReQueriedAmountDoesNotMatch() {
        PaymentDtos.TossWebhookRequest request = request("DONE");
        when(provider.getPaymentStatus(PAYMENT_KEY)).thenReturn(new PaymentProvider.PaymentResult(
                true, PAYMENT_KEY, "PAID", null, ORDER_ID, AMOUNT + 1));

        assertThatThrownBy(() -> service.receive(TRANSMISSION_ID, request))
                .isInstanceOf(BusinessException.class);
        verify(persistence, never()).record(
                anyString(), anyString(), eq(request), anyString());
    }

    @Test
    void persistenceTreatsRepeatedTransmissionIdAsDuplicate() {
        PaymentRepository payments = mock(PaymentRepository.class);
        PaymentEventRepository events = mock(PaymentEventRepository.class);
        PaymentTransactionService transactionService = mock(PaymentTransactionService.class);
        TossWebhookPersistenceService persistenceService = new TossWebhookPersistenceService(
                payments, events, transactionService);
        PaymentEvent stored = mock(PaymentEvent.class);
        when(stored.getPayloadHash()).thenReturn("a".repeat(64));
        when(stored.getProcessedAt()).thenReturn(Instant.now());
        when(events.findByProviderEventId(TRANSMISSION_ID)).thenReturn(Optional.of(stored));

        PaymentDtos.TossWebhookResponse response = persistenceService.record(
                TRANSMISSION_ID, "a".repeat(64), request("DONE"), "PAID");

        assertThat(response.duplicate()).isTrue();
        verify(transactionService, never()).applyTossWebhookStatus(
                org.mockito.ArgumentMatchers.anyLong(),
                anyString(), anyString(),
                org.mockito.ArgumentMatchers.anyLong(), anyString());
    }

    private PaymentDtos.TossWebhookRequest request(String status) {
        return new PaymentDtos.TossWebhookRequest(
                "PAYMENT_STATUS_CHANGED",
                new PaymentDtos.TossWebhookPayment(PAYMENT_KEY, ORDER_ID, status, AMOUNT));
    }
}
