package com.tinysecondhand.marketplace.payment.controller;

import com.tinysecondhand.marketplace.payment.dto.PaymentDtos;
import com.tinysecondhand.marketplace.payment.service.TossPaymentWebhookService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments/webhooks/toss")
public class TossPaymentWebhookController {
    private final TossPaymentWebhookService webhooks;

    public TossPaymentWebhookController(TossPaymentWebhookService webhooks) {
        this.webhooks = webhooks;
    }

    @PostMapping
    public PaymentDtos.TossWebhookResponse receive(
            @RequestHeader("tosspayments-webhook-transmission-id") String transmissionId,
            @Valid @RequestBody PaymentDtos.TossWebhookRequest request) {
        return webhooks.receive(transmissionId, request);
    }
}
