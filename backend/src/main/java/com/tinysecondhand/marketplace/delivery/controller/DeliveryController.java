package com.tinysecondhand.marketplace.delivery.controller;

import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.delivery.service.DeliveryService;
import com.tinysecondhand.marketplace.trade.dto.TradeDtos;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import java.util.List;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/deliveries")
public class DeliveryController {
    private final DeliveryService deliveries;

    public DeliveryController(DeliveryService deliveries) {
        this.deliveries = deliveries;
    }

    @PostMapping("/transactions/{transactionId}/address")
    @ResponseStatus(HttpStatus.CREATED)
    public TradeDtos.DeliveryResponse address(
            @PathVariable Long transactionId,
            @Valid @RequestBody TradeDtos.DeliveryAddressRequest request) {
        return deliveries.registerAddress(transactionId, CurrentUser.require().id(), request);
    }

    @PostMapping("/transactions/{transactionId}/ship")
    public TradeDtos.DeliveryResponse ship(
            @PathVariable Long transactionId,
            @Valid @RequestBody TradeDtos.ShippingRequest request) {
        return deliveries.ship(transactionId, CurrentUser.require().id(), request);
    }

    @PostMapping("/transactions/{transactionId}/delivered")
    public TradeDtos.DeliveryResponse delivered(@PathVariable Long transactionId) {
        return deliveries.delivered(transactionId, CurrentUser.require().id());
    }

    @GetMapping("/transactions/{transactionId}")
    public TradeDtos.DeliveryResponse detail(@PathVariable Long transactionId) {
        return deliveries.detail(transactionId, CurrentUser.require().id());
    }

    @PostMapping("/transactions/{transactionId}/direct-schedules")
    @ResponseStatus(HttpStatus.CREATED)
    public TradeDtos.DirectScheduleResponse schedule(
            @PathVariable Long transactionId,
            @Valid @RequestBody TradeDtos.DirectScheduleRequest request) {
        return deliveries.propose(transactionId, CurrentUser.require().id(), request);
    }

    @GetMapping("/transactions/{transactionId}/direct-schedules")
    public List<TradeDtos.DirectScheduleResponse> schedules(@PathVariable Long transactionId) {
        return deliveries.schedules(transactionId, CurrentUser.require().id());
    }

    @PostMapping("/direct-schedules/{scheduleId}/accept")
    public TradeDtos.DirectScheduleResponse accept(@PathVariable Long scheduleId) {
        return deliveries.acceptSchedule(scheduleId, CurrentUser.require().id());
    }

    @PostMapping("/transactions/{transactionId}/confirm")
    public TradeDtos.TradeResponse confirm(@PathVariable Long transactionId) {
        return deliveries.confirmPurchase(transactionId, CurrentUser.require().id());
    }
}
