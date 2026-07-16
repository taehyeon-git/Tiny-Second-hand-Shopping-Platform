package com.tinysecondhand.marketplace.trade.policy;

import static org.assertj.core.api.Assertions.assertThat;

import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import org.junit.jupiter.api.Test;

class TradeStatusPolicyTest {
    private final TradeStatusPolicy policy = new TradeStatusPolicy();

    @Test
    void allowsOnlyDocumentedShippingFlow() {
        assertThat(policy.canTransition(TradeStatus.REQUESTED, TradeStatus.ACCEPTED)).isTrue();
        assertThat(policy.canTransition(TradeStatus.ACCEPTED, TradeStatus.PAYMENT_PENDING)).isTrue();
        assertThat(policy.canTransition(TradeStatus.PAYMENT_PENDING, TradeStatus.PAID)).isTrue();
        assertThat(policy.canTransition(TradeStatus.PAID, TradeStatus.PREPARING_SHIPMENT)).isTrue();
        assertThat(policy.canTransition(TradeStatus.PREPARING_SHIPMENT, TradeStatus.SHIPPED)).isTrue();
        assertThat(policy.canTransition(TradeStatus.SHIPPED, TradeStatus.DELIVERED)).isTrue();
        assertThat(policy.canTransition(TradeStatus.DELIVERED, TradeStatus.PURCHASE_CONFIRMED)).isTrue();
        assertThat(policy.canTransition(TradeStatus.PURCHASE_CONFIRMED, TradeStatus.COMPLETED)).isTrue();
    }

    @Test
    void blocksBackwardAndArbitraryTransitions() {
        assertThat(policy.canTransition(TradeStatus.COMPLETED, TradeStatus.PAID)).isFalse();
        assertThat(policy.canTransition(TradeStatus.REQUESTED, TradeStatus.PAID)).isFalse();
        assertThat(policy.canTransition(TradeStatus.SHIPPED, TradeStatus.CANCELLED)).isFalse();
    }
}
