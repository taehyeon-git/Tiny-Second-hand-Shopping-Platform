package com.tinysecondhand.marketplace.trade.policy;

import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class TradeStatusPolicy {
    private final Map<TradeStatus, EnumSet<TradeStatus>> transitions = new EnumMap<>(TradeStatus.class);

    public TradeStatusPolicy() {
        allow(TradeStatus.REQUESTED, TradeStatus.ACCEPTED, TradeStatus.REJECTED, TradeStatus.CANCELLED);
        allow(TradeStatus.ACCEPTED, TradeStatus.PAYMENT_PENDING, TradeStatus.CANCELLED);
        allow(TradeStatus.PAYMENT_PENDING, TradeStatus.PAID, TradeStatus.CANCELLED);
        allow(TradeStatus.PAID, TradeStatus.PREPARING_SHIPMENT, TradeStatus.DIRECT_MEETING_PENDING,
                TradeStatus.CANCEL_REQUESTED, TradeStatus.REFUND_REQUESTED, TradeStatus.DISPUTED);
        allow(TradeStatus.PREPARING_SHIPMENT, TradeStatus.SHIPPED, TradeStatus.CANCEL_REQUESTED, TradeStatus.DISPUTED);
        allow(TradeStatus.SHIPPED, TradeStatus.DELIVERED, TradeStatus.DISPUTED);
        allow(TradeStatus.DIRECT_MEETING_PENDING, TradeStatus.PURCHASE_CONFIRMED, TradeStatus.DISPUTED);
        allow(TradeStatus.DELIVERED, TradeStatus.PURCHASE_CONFIRMED, TradeStatus.DISPUTED);
        allow(TradeStatus.PURCHASE_CONFIRMED, TradeStatus.COMPLETED);
        allow(TradeStatus.CANCEL_REQUESTED, TradeStatus.CANCELLED, TradeStatus.REFUND_REQUESTED, TradeStatus.DISPUTED);
        allow(TradeStatus.REFUND_REQUESTED, TradeStatus.REFUNDED, TradeStatus.DISPUTED);
        allow(TradeStatus.DISPUTED,
                TradeStatus.PAID,
                TradeStatus.PREPARING_SHIPMENT,
                TradeStatus.SHIPPED,
                TradeStatus.DIRECT_MEETING_PENDING,
                TradeStatus.DELIVERED,
                TradeStatus.CANCEL_REQUESTED,
                TradeStatus.REFUND_REQUESTED,
                TradeStatus.REFUNDED,
                TradeStatus.COMPLETED,
                TradeStatus.CANCELLED);
    }

    public boolean canTransition(TradeStatus from, TradeStatus to) {
        return transitions.getOrDefault(from, EnumSet.noneOf(TradeStatus.class)).contains(to);
    }

    private void allow(TradeStatus from, TradeStatus... targets) {
        transitions.put(from, EnumSet.of(targets[0], targets));
    }
}
