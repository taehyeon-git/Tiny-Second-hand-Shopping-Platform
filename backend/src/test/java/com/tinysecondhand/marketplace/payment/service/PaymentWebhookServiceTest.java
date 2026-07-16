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
        Payment payment = mock(Payment.class);
        PaymentWebhookService service = new PaymentWebhookService(payments, events, SECRET);
        PaymentWebhookDtos.Request request =
                new PaymentWebhookDtos.Request("evt_duplicate_001", 42L, "PAYMENT_CONFIRMED");
        String signature = sign("evt_duplicate_001:42:PAYMENT_CONFIRMED");

        when(events.findByProviderEventId(request.providerEventId())).thenReturn(Optional.empty());
        when(payments.findById(42L)).thenReturn(Optional.of(payment));
        PaymentWebhookDtos.Response first = service.receive(request, signature);

        ArgumentCaptor<PaymentEvent> captor = ArgumentCaptor.forClass(PaymentEvent.class);
        verify(events).save(captor.capture());
        PaymentEvent stored = captor.getValue();
        assertThat(first.duplicate()).isFalse();
        assertThat(stored.isSignatureValid()).isTrue();
        assertThat(stored.getProcessedAt()).isNotNull();

        when(events.findByProviderEventId(request.providerEventId())).thenReturn(Optional.of(stored));
        PaymentWebhookDtos.Response repeated = service.receive(request, signature);
        assertThat(repeated.duplicate()).isTrue();
        verify(events).save(stored);
    }

    @Test
    void rejectsInvalidSignatureBeforeLookingUpPayment() {
        PaymentRepository payments = mock(PaymentRepository.class);
        PaymentEventRepository events = mock(PaymentEventRepository.class);
        PaymentWebhookService service = new PaymentWebhookService(payments, events, SECRET);
        PaymentWebhookDtos.Request request =
                new PaymentWebhookDtos.Request("evt_invalid_001", 42L, "PAYMENT_CONFIRMED");

        assertThatThrownBy(() -> service.receive(request, "invalid"))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    private String sign(String canonical) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
    }
}
