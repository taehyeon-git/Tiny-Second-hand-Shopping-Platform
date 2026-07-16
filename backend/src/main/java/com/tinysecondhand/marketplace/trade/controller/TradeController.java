package com.tinysecondhand.marketplace.trade.controller;

import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.trade.dto.TradeDtos;
import com.tinysecondhand.marketplace.trade.service.TradeService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transactions")
public class TradeController {
    private final TradeService trades;

    public TradeController(TradeService trades) {
        this.trades = trades;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TradeDtos.TradeResponse request(@Valid @RequestBody TradeDtos.PurchaseRequest request) {
        return trades.request(CurrentUser.require().id(), request.productId(), request.tradeMethod());
    }

    @GetMapping
    public List<TradeDtos.TradeResponse> mine() {
        return trades.mine(CurrentUser.require().id());
    }

    @GetMapping("/{transactionId}")
    public TradeDtos.TradeResponse detail(@PathVariable Long transactionId) {
        return trades.detail(transactionId, CurrentUser.require().id());
    }

    @PostMapping("/{transactionId}/accept")
    public TradeDtos.TradeResponse accept(@PathVariable Long transactionId) {
        return trades.accept(transactionId, CurrentUser.require().id());
    }

    @PostMapping("/{transactionId}/reject")
    public TradeDtos.TradeResponse reject(
            @PathVariable Long transactionId,
            @Valid @RequestBody TradeDtos.ReasonRequest request) {
        return trades.reject(transactionId, CurrentUser.require().id(), request.reason());
    }

    @PostMapping("/{transactionId}/cancel")
    public TradeDtos.TradeResponse cancel(
            @PathVariable Long transactionId,
            @Valid @RequestBody TradeDtos.ReasonRequest request) {
        return trades.cancel(transactionId, CurrentUser.require().id(), request.reason());
    }
}
