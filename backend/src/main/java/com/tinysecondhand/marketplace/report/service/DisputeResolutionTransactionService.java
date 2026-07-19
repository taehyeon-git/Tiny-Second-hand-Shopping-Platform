package com.tinysecondhand.marketplace.report.service;

import com.tinysecondhand.marketplace.audit.service.AuditService;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.notification.service.NotificationService;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.report.dto.ReportDtos;
import com.tinysecondhand.marketplace.report.entity.Dispute;
import com.tinysecondhand.marketplace.report.repository.DisputeRepository;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.entity.TradeTransaction;
import com.tinysecondhand.marketplace.trade.repository.TradeStatusHistoryRepository;
import com.tinysecondhand.marketplace.trade.service.TradeService;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DisputeResolutionTransactionService {
    private final DisputeRepository disputes;
    private final TradeStatusHistoryRepository histories;
    private final TradeService trades;
    private final UserRepository users;
    private final AuditService audit;
    private final NotificationService notifications;

    public DisputeResolutionTransactionService(
            DisputeRepository disputes,
            TradeStatusHistoryRepository histories,
            TradeService trades,
            UserRepository users,
            AuditService audit,
            NotificationService notifications) {
        this.disputes = disputes;
        this.histories = histories;
        this.trades = trades;
        this.users = users;
        this.audit = audit;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public Preparation prepare(Long disputeId, Long adminId, String action) {
        Dispute dispute = disputes.findById(disputeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!"OPEN".equals(dispute.getStatus())) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        requireAdmin(adminId);
        String selected = normalizeAction(action);
        TradeStatus previous = histories
                .findTopByTransactionIdAndToStatusOrderByIdDesc(
                        dispute.getTransaction().getId(), TradeStatus.DISPUTED)
                .map(history -> history.getFromStatus())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_STATE));
        return new Preparation(
                disputeId,
                dispute.getTransaction().getId(),
                dispute.getOpenedBy().getId(),
                selected,
                previous);
    }

    @Transactional
    public ReportDtos.DisputeResponse complete(
            Preparation preparation, Long adminId, String resolution) {
        Dispute dispute = disputes.findByIdForUpdate(preparation.disputeId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!"OPEN".equals(dispute.getStatus())) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        User admin = requireAdmin(adminId);
        TradeTransaction transaction = trades.requireLocked(dispute.getTransaction().getId());
        if (preparation.action().equals("REFUND") || preparation.action().equals("CANCEL")) {
            TradeStatus expected = preparation.action().equals("REFUND")
                    ? TradeStatus.REFUNDED : TradeStatus.CANCELLED;
            if (transaction.getStatus() != expected) {
                throw new BusinessException(ErrorCode.INVALID_STATE);
            }
        } else {
            TradeStatus target = switch (preparation.action()) {
                case "RESUME" -> preparation.previousStatus();
                case "COMPLETE" -> TradeStatus.COMPLETED;
                case "CANCEL" -> TradeStatus.CANCELLED;
                default -> throw new BusinessException(ErrorCode.INVALID_REQUEST);
            };
            trades.transition(transaction, target, admin, resolution);
            if (target == TradeStatus.CANCELLED
                    && transaction.getProduct().getSaleStatus() == SaleStatus.RESERVED) {
                transaction.getProduct().changeSaleStatus(SaleStatus.ON_SALE);
            }
            if (target == TradeStatus.COMPLETED
                    && transaction.getProduct().getSaleStatus() == SaleStatus.RESERVED) {
                transaction.getProduct().changeSaleStatus(SaleStatus.SOLD);
            }
        }
        dispute.resolve(admin, resolution);
        audit.record(admin, "DISPUTE_" + preparation.action(), "DISPUTE", preparation.disputeId(),
                resolution, "OPEN", "RESOLVED");
        notifyParties(transaction, resolution);
        return map(dispute);
    }

    private String normalizeAction(String action) {
        String selected = action == null ? "" : action.trim().toUpperCase(Locale.ROOT);
        if (selected.equals("RESOLVE")) {
            selected = "RESUME";
        }
        if (!selected.equals("RESUME")
                && !selected.equals("COMPLETE")
                && !selected.equals("CANCEL")
                && !selected.equals("REFUND")) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        return selected;
    }

    private User requireAdmin(Long adminId) {
        User admin = users.findById(adminId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!admin.getRole().name().equals("ADMIN")) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return admin;
    }

    private void notifyParties(TradeTransaction transaction, String resolution) {
        notifications.send(transaction.getBuyer().getId(), "DISPUTE_RESOLVED",
                "분쟁 처리가 완료되었습니다.", resolution, "/transactions/" + transaction.getId());
        notifications.send(transaction.getSeller().getId(), "DISPUTE_RESOLVED",
                "분쟁 처리가 완료되었습니다.", resolution, "/transactions/" + transaction.getId());
    }

    private ReportDtos.DisputeResponse map(Dispute dispute) {
        return new ReportDtos.DisputeResponse(
                dispute.getId(),
                dispute.getTransaction().getId(),
                dispute.getOpenedBy().getId(),
                dispute.getReason(),
                dispute.getStatus(),
                dispute.getResolution(),
                dispute.getCreatedAt());
    }

    public record Preparation(
            Long disputeId,
            Long transactionId,
            Long refundActorId,
            String action,
            TradeStatus previousStatus) {}
}
