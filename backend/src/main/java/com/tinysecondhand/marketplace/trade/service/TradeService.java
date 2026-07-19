package com.tinysecondhand.marketplace.trade.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.product.entity.Product;
import com.tinysecondhand.marketplace.notification.service.NotificationService;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.product.entity.TradeMethod;
import com.tinysecondhand.marketplace.product.repository.ProductRepository;
import com.tinysecondhand.marketplace.trade.dto.TradeDtos;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.entity.TradeStatusHistory;
import com.tinysecondhand.marketplace.trade.entity.TradeTransaction;
import com.tinysecondhand.marketplace.trade.policy.TradeStatusPolicy;
import com.tinysecondhand.marketplace.trade.repository.TradeStatusHistoryRepository;
import com.tinysecondhand.marketplace.trade.repository.TradeTransactionRepository;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import com.tinysecondhand.marketplace.user.service.UserService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TradeService {
    private final TradeTransactionRepository transactions;
    private final TradeStatusHistoryRepository histories;
    private final ProductRepository products;
    private final UserRepository users;
    private final UserService userService;
    private final TradeStatusPolicy policy;
    private final NotificationService notifications;

    public TradeService(
            TradeTransactionRepository transactions,
            TradeStatusHistoryRepository histories,
            ProductRepository products,
            UserRepository users,
            UserService userService,
            TradeStatusPolicy policy,
            NotificationService notifications) {
        this.transactions = transactions;
        this.histories = histories;
        this.products = products;
        this.users = users;
        this.userService = userService;
        this.policy = policy;
        this.notifications = notifications;
    }

    @Transactional
    public TradeDtos.TradeResponse request(Long buyerId, Long productId, TradeMethod requestedMethod) {
        Product product = products.findByIdForUpdate(productId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (product.getSaleStatus() != SaleStatus.ON_SALE) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "판매 중인 상품에만 구매 요청할 수 있습니다.");
        }
        if (product.getSeller().getId().equals(buyerId)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "자신의 상품은 구매할 수 없습니다.");
        }
        if (!allowedMethod(product.getTradeMethod(), requestedMethod)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "판매자가 지원하지 않는 거래 방식입니다.");
        }
        if (userService.isBlockedEitherWay(buyerId, product.getSeller().getId())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        User buyer = requireUser(buyerId);
        TradeTransaction transaction = transactions.save(new TradeTransaction(
                product, buyer, product.getSeller(), requestedMethod));
        histories.save(new TradeStatusHistory(
                transaction, null, TradeStatus.REQUESTED, buyer, "구매 요청"));
        notifications.send(
                product.getSeller().getId(),
                "PURCHASE_REQUEST",
                "새 구매 요청이 도착했습니다.",
                product.getTitle() + " 상품의 구매 요청을 확인해 주세요.",
                "/transactions/" + transaction.getId());
        return map(transaction);
    }

    @Transactional
    public TradeDtos.TradeResponse accept(Long transactionId, Long sellerId) {
        TradeTransaction transaction = requireLocked(transactionId);
        if (!transaction.getSeller().getId().equals(sellerId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        Product product = products.findByIdForUpdate(transaction.getProduct().getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (product.getSaleStatus() != SaleStatus.ON_SALE || transaction.getStatus() != TradeStatus.REQUESTED) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "이미 다른 구매 요청이 처리되었습니다.");
        }
        User seller = requireUser(sellerId);
        transition(transaction, TradeStatus.ACCEPTED, seller, "판매자가 구매 요청 수락");
        transition(transaction, TradeStatus.PAYMENT_PENDING, seller, "결제 대기 시작");
        product.changeSaleStatus(SaleStatus.RESERVED);
        notifications.send(
                transaction.getBuyer().getId(),
                "PURCHASE_ACCEPTED",
                "구매 요청이 수락되었습니다.",
                "안전하게 결제를 진행해 주세요.",
                "/transactions/" + transaction.getId());
        transactions.findAllByProductIdAndStatus(product.getId(), TradeStatus.REQUESTED).stream()
                .filter(other -> !other.getId().equals(transactionId))
                .forEach(other -> transition(other, TradeStatus.REJECTED, seller, "다른 구매 요청이 수락되어 자동 거절"));
        return map(transaction);
    }

    @Transactional
    public TradeDtos.TradeResponse reject(Long transactionId, Long sellerId, String reason) {
        TradeTransaction transaction = requireLocked(transactionId);
        if (!transaction.getSeller().getId().equals(sellerId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        transition(transaction, TradeStatus.REJECTED, requireUser(sellerId), reason);
        notifications.send(
                transaction.getBuyer().getId(),
                "PURCHASE_REJECTED",
                "구매 요청이 거절되었습니다.",
                reason,
                "/transactions/" + transaction.getId());
        return map(transaction);
    }

    @Transactional
    public TradeDtos.TradeResponse cancel(Long transactionId, Long actorId, String reason) {
        TradeTransaction transaction = requireLocked(transactionId);
        requireParty(transaction, actorId);
        TradeStatus status = transaction.getStatus();
        if (status == TradeStatus.REQUESTED || status == TradeStatus.ACCEPTED || status == TradeStatus.PAYMENT_PENDING) {
            transition(transaction, TradeStatus.CANCELLED, requireUser(actorId), reason);
            if (transaction.getProduct().getSaleStatus() == SaleStatus.RESERVED) {
                transaction.getProduct().changeSaleStatus(SaleStatus.ON_SALE);
            }
        } else if (status == TradeStatus.PAID || status == TradeStatus.PREPARING_SHIPMENT) {
            transition(transaction, TradeStatus.CANCEL_REQUESTED, requireUser(actorId), reason);
        } else {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        return map(transaction);
    }

    @Transactional(readOnly = true)
    public TradeDtos.TradeResponse detail(Long transactionId, Long actorId) {
        TradeTransaction transaction = transactions.findById(transactionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        requireParty(transaction, actorId);
        return map(transaction);
    }

    @Transactional(readOnly = true)
    public List<TradeDtos.TradeResponse> mine(Long userId) {
        return transactions.findMine(userId).stream().map(this::map).toList();
    }

    @Transactional
    public TradeTransaction requireLockedParty(Long transactionId, Long actorId) {
        TradeTransaction transaction = requireLocked(transactionId);
        requireParty(transaction, actorId);
        return transaction;
    }

    @Transactional(readOnly = true)
    public TradeTransaction requirePartyTransaction(Long transactionId, Long actorId) {
        TradeTransaction transaction = transactions.findById(transactionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        requireParty(transaction, actorId);
        return transaction;
    }

    @Transactional
    public void transition(
            TradeTransaction transaction, TradeStatus target, User actor, String reason) {
        TradeStatus from = transaction.transition(target, policy);
        histories.save(new TradeStatusHistory(transaction, from, target, actor, reason));
    }

    public TradeTransaction requireLocked(Long id) {
        return transactions.findByIdForUpdate(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    public User requireUser(Long id) {
        return users.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    public void requireParty(TradeTransaction transaction, Long actorId) {
        if (!transaction.isParty(actorId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
    }

    public TradeDtos.TradeResponse map(TradeTransaction transaction) {
        List<TradeDtos.HistoryResponse> history = histories
                .findAllByTransactionIdOrderByIdAsc(transaction.getId()).stream()
                .map(item -> new TradeDtos.HistoryResponse(
                        item.getFromStatus(),
                        item.getToStatus(),
                        item.getActor() == null ? null : item.getActor().getId(),
                        item.getReason(),
                        item.getCreatedAt()))
                .toList();
        return new TradeDtos.TradeResponse(
                transaction.getId(),
                transaction.getProduct().getId(),
                transaction.getProduct().getTitle(),
                transaction.getBuyer().getId(),
                transaction.getBuyer().getNickname(),
                transaction.getSeller().getId(),
                transaction.getSeller().getNickname(),
                transaction.getStatus(),
                transaction.getTradeMethod(),
                transaction.getAgreedPrice(),
                transaction.getCreatedAt(),
                history);
    }

    private boolean allowedMethod(TradeMethod offered, TradeMethod requested) {
        return offered == TradeMethod.BOTH
                ? requested == TradeMethod.SHIPPING || requested == TradeMethod.DIRECT
                : offered == requested;
    }
}
