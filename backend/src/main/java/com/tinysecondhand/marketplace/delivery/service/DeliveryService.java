package com.tinysecondhand.marketplace.delivery.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.common.security.FieldEncryptionService;
import com.tinysecondhand.marketplace.delivery.entity.Delivery;
import com.tinysecondhand.marketplace.delivery.entity.DirectTradeSchedule;
import com.tinysecondhand.marketplace.delivery.repository.DeliveryRepository;
import com.tinysecondhand.marketplace.delivery.repository.DirectTradeScheduleRepository;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.notification.service.NotificationService;
import com.tinysecondhand.marketplace.product.entity.TradeMethod;
import com.tinysecondhand.marketplace.trade.dto.TradeDtos;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.entity.TradeTransaction;
import com.tinysecondhand.marketplace.trade.service.TradeService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliveryService {
    private final DeliveryRepository deliveries;
    private final DirectTradeScheduleRepository schedules;
    private final TradeService trades;
    private final FieldEncryptionService encryption;
    private final NotificationService notifications;

    public DeliveryService(
            DeliveryRepository deliveries,
            DirectTradeScheduleRepository schedules,
            TradeService trades,
            FieldEncryptionService encryption,
            NotificationService notifications) {
        this.deliveries = deliveries;
        this.schedules = schedules;
        this.trades = trades;
        this.encryption = encryption;
        this.notifications = notifications;
    }

    @Transactional
    public TradeDtos.DeliveryResponse registerAddress(
            Long transactionId, Long buyerId, TradeDtos.DeliveryAddressRequest request) {
        TradeTransaction transaction = trades.requireLocked(transactionId);
        if (!transaction.getBuyer().getId().equals(buyerId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (transaction.getTradeMethod() != TradeMethod.SHIPPING
                || transaction.getStatus() != TradeStatus.PAYMENT_PENDING) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        Delivery delivery = deliveries.findByTransactionId(transactionId).orElse(null);
        if (delivery == null) {
            delivery = deliveries.save(new Delivery(
                        transaction,
                        request.recipientName(),
                        encryption.encrypt(request.phone()),
                        request.postalCode(),
                        encryption.encrypt(request.address()),
                        encryption.encrypt(request.detailAddress())));
        } else {
            delivery.changeAddress(
                    request.recipientName(),
                    encryption.encrypt(request.phone()),
                    request.postalCode(),
                    encryption.encrypt(request.address()),
                    encryption.encrypt(request.detailAddress()));
        }
        return map(delivery, buyerId, transaction);
    }

    @Transactional
    public TradeDtos.DeliveryResponse ship(
            Long transactionId, Long sellerId, TradeDtos.ShippingRequest request) {
        TradeTransaction transaction = trades.requireLocked(transactionId);
        if (!transaction.getSeller().getId().equals(sellerId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (transaction.getStatus() != TradeStatus.PAID) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        Delivery delivery = deliveries.findByTransactionId(transactionId)
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.INVALID_STATE, "구매자가 배송지를 먼저 등록해야 합니다."));
        trades.transition(transaction, TradeStatus.PREPARING_SHIPMENT, transaction.getSeller(), "배송 준비");
        delivery.ship(request.courier(), request.trackingNumber());
        trades.transition(transaction, TradeStatus.SHIPPED, transaction.getSeller(), "송장 등록");
        notifications.send(
                transaction.getBuyer().getId(),
                "SHIPPED",
                "상품이 발송되었습니다.",
                request.courier() + " " + request.trackingNumber(),
                "/transactions/" + transaction.getId());
        return map(delivery, sellerId, transaction);
    }

    @Transactional
    public TradeDtos.DeliveryResponse delivered(Long transactionId, Long buyerId) {
        TradeTransaction transaction = trades.requireLocked(transactionId);
        if (!transaction.getBuyer().getId().equals(buyerId) || transaction.getStatus() != TradeStatus.SHIPPED) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        Delivery delivery = deliveries.findByTransactionId(transactionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        delivery.delivered();
        trades.transition(transaction, TradeStatus.DELIVERED, transaction.getBuyer(), "배송 수령 확인");
        return map(delivery, buyerId, transaction);
    }

    @Transactional(readOnly = true)
    public TradeDtos.DeliveryResponse detail(Long transactionId, Long actorId) {
        TradeTransaction transaction = trades.requirePartyTransaction(transactionId, actorId);
        return deliveries.findByTransactionId(transaction.getId())
                .map(delivery -> map(delivery, actorId, transaction))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    @Transactional
    public TradeDtos.DirectScheduleResponse propose(
            Long transactionId, Long actorId, TradeDtos.DirectScheduleRequest request) {
        TradeTransaction transaction = trades.requireLockedParty(transactionId, actorId);
        if (transaction.getTradeMethod() != TradeMethod.DIRECT || transaction.getStatus() != TradeStatus.PAID) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        DirectTradeSchedule schedule = schedules.save(new DirectTradeSchedule(
                transaction,
                trades.requireUser(actorId),
                encryption.encrypt(request.location()),
                request.meetingAt()));
        return map(schedule, true);
    }

    @Transactional
    public TradeDtos.DirectScheduleResponse acceptSchedule(Long scheduleId, Long actorId) {
        DirectTradeSchedule schedule = schedules.findById(scheduleId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        TradeTransaction transaction = trades.requireLockedParty(schedule.getTransaction().getId(), actorId);
        if (schedule.getProposer().getId().equals(actorId)
                || transaction.getStatus() != TradeStatus.PAID
                || !"PROPOSED".equals(schedule.getStatus())) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        schedule.accept();
        trades.transition(transaction, TradeStatus.DIRECT_MEETING_PENDING, trades.requireUser(actorId), "직거래 일정 수락");
        notifications.send(
                schedule.getProposer().getId(),
                "DIRECT_SCHEDULE_ACCEPTED",
                "직거래 일정이 확정되었습니다.",
                "약속 시간과 장소를 확인해 주세요.",
                "/transactions/" + transaction.getId());
        return map(schedule, true);
    }

    @Transactional(readOnly = true)
    public List<TradeDtos.DirectScheduleResponse> schedules(Long transactionId, Long actorId) {
        TradeTransaction transaction = trades.requirePartyTransaction(transactionId, actorId);
        if (transaction.getTradeMethod() != TradeMethod.DIRECT) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        boolean exposeLocation = transaction.getStatus() != TradeStatus.COMPLETED
                && transaction.getStatus() != TradeStatus.CANCELLED
                && transaction.getStatus() != TradeStatus.REFUNDED;
        return schedules.findAllByTransactionIdOrderByCreatedAtDesc(transactionId).stream()
                .map(schedule -> map(schedule, exposeLocation))
                .toList();
    }

    @Transactional
    public com.tinysecondhand.marketplace.trade.dto.TradeDtos.TradeResponse confirmPurchase(
            Long transactionId, Long buyerId) {
        TradeTransaction transaction = trades.requireLocked(transactionId);
        if (!transaction.getBuyer().getId().equals(buyerId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (transaction.getStatus() != TradeStatus.DELIVERED
                && transaction.getStatus() != TradeStatus.DIRECT_MEETING_PENDING) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        trades.transition(transaction, TradeStatus.PURCHASE_CONFIRMED, transaction.getBuyer(), "구매 확정");
        trades.transition(transaction, TradeStatus.COMPLETED, transaction.getBuyer(), "거래 완료");
        if (transaction.getProduct().getSaleStatus() == SaleStatus.RESERVED) {
            transaction.getProduct().changeSaleStatus(SaleStatus.SOLD);
        }
        notifications.send(
                transaction.getSeller().getId(),
                "PURCHASE_CONFIRMED",
                "구매자가 거래를 확정했습니다.",
                "이제 서로 후기를 남길 수 있습니다.",
                "/transactions/" + transaction.getId());
        return trades.map(transaction);
    }

    private TradeDtos.DeliveryResponse map(
            Delivery delivery, Long actorId, TradeTransaction transaction) {
        boolean buyer = transaction.getBuyer().getId().equals(actorId);
        boolean sellerMayShip = transaction.getSeller().getId().equals(actorId)
                && transaction.getStatus() != TradeStatus.REQUESTED
                && transaction.getStatus() != TradeStatus.ACCEPTED
                && transaction.getStatus() != TradeStatus.PAYMENT_PENDING
                && transaction.getStatus() != TradeStatus.REJECTED;
        boolean exposeShippingFields = buyer || sellerMayShip;
        String phone = encryption.decrypt(delivery.getPhoneEncrypted());
        String maskedPhone = phone.replaceAll("(?<=.{3}).(?=.{4})", "*");
        return new TradeDtos.DeliveryResponse(
                delivery.getId(),
                delivery.getTransaction().getId(),
                exposeShippingFields ? delivery.getRecipientName() : null,
                exposeShippingFields ? maskedPhone : null,
                exposeShippingFields ? delivery.getPostalCode() : null,
                exposeShippingFields ? encryption.decrypt(delivery.getAddressEncrypted()) : null,
                exposeShippingFields ? encryption.decrypt(delivery.getDetailAddressEncrypted()) : null,
                delivery.getCourier(),
                delivery.getTrackingNumber(),
                delivery.getStatus());
    }

    private TradeDtos.DirectScheduleResponse map(DirectTradeSchedule schedule, boolean exposeLocation) {
        return new TradeDtos.DirectScheduleResponse(
                schedule.getId(),
                schedule.getTransaction().getId(),
                schedule.getProposer().getId(),
                exposeLocation ? encryption.decrypt(schedule.getLocationEncrypted()) : null,
                schedule.getMeetingAt(),
                schedule.getStatus());
    }
}
