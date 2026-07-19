package com.tinysecondhand.marketplace.payment.controller;

import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.payment.dto.PaymentDtos;
import com.tinysecondhand.marketplace.payment.service.PaymentService;
import com.tinysecondhand.marketplace.payment.dto.PaymentWebhookDtos;
import com.tinysecondhand.marketplace.payment.service.PaymentWebhookService;
import com.tinysecondhand.marketplace.trade.dto.TradeDtos;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private final PaymentService payments;
    private final PaymentWebhookService webhooks;

    public PaymentController(PaymentService payments, PaymentWebhookService webhooks) {
        this.payments = payments;
        this.webhooks = webhooks;
    }

    @GetMapping("/config")
    public PaymentDtos.ProviderConfigResponse config() {
        return payments.providerConfig();
    }

    @PostMapping("/transactions/{transactionId}")
    @ResponseStatus(HttpStatus.CREATED)
    public TradeDtos.PaymentResponse pay(
            @PathVariable Long transactionId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody(required = false) PaymentAmountRequest request) {
        return payments.pay(
                transactionId,
                CurrentUser.require().id(),
                idempotencyKey,
                request == null ? null : request.amount());
    }

    @PostMapping("/transactions/{transactionId}/refund")
    public TradeDtos.PaymentResponse refund(
            @PathVariable Long transactionId,
            @Valid @RequestBody TradeDtos.ReasonRequest request) {
        return payments.refund(transactionId, CurrentUser.require().id(), request.reason());
    }

    @PostMapping("/toss/prepare")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentDtos.TossPrepareResponse prepareToss(
            @Valid @RequestBody PaymentDtos.TossPrepareRequest request) {
        return payments.prepareToss(request.transactionId(), CurrentUser.require().id());
    }

    @PostMapping("/toss/confirm")
    public TradeDtos.PaymentResponse confirmToss(
            @Valid @RequestBody PaymentDtos.TossConfirmRequest request) {
        return payments.confirmToss(
                CurrentUser.require().id(),
                request.paymentKey(),
                request.orderId(),
                request.amount());
    }

    @PostMapping("/toss/fail")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void failToss(@Valid @RequestBody PaymentDtos.TossFailRequest request) {
        payments.failTossAuthentication(
                CurrentUser.require().id(), request.orderId(), request.code());
    }

    @GetMapping("/{paymentId}")
    public PaymentDtos.PaymentStatusResponse payment(@PathVariable Long paymentId) {
        return payments.paymentStatus(paymentId, CurrentUser.require());
    }

    @PostMapping("/webhooks/mock")
    public PaymentWebhookDtos.Response webhook(
            @RequestHeader("X-Payment-Signature") String signature,
            @Valid @RequestBody PaymentWebhookDtos.Request request) {
        return webhooks.receive(request, signature);
    }

    public record PaymentAmountRequest(Long amount) {}
}
