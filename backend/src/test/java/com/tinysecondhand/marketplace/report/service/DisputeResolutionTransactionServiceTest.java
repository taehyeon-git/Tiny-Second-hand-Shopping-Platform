package com.tinysecondhand.marketplace.report.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tinysecondhand.marketplace.audit.service.AuditService;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.notification.service.NotificationService;
import com.tinysecondhand.marketplace.product.entity.Product;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.report.entity.Dispute;
import com.tinysecondhand.marketplace.report.repository.DisputeRepository;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.entity.TradeStatusHistory;
import com.tinysecondhand.marketplace.trade.entity.TradeTransaction;
import com.tinysecondhand.marketplace.trade.repository.TradeStatusHistoryRepository;
import com.tinysecondhand.marketplace.trade.service.TradeService;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.entity.UserRole;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class DisputeResolutionTransactionServiceTest {
    @Mock DisputeRepository disputes;
    @Mock TradeStatusHistoryRepository histories;
    @Mock TradeService trades;
    @Mock UserRepository users;
    @Mock AuditService audit;
    @Mock NotificationService notifications;
    @Mock TradeTransaction transaction;
    @Mock TradeStatusHistory disputedHistory;
    @Mock Product product;

    private DisputeResolutionTransactionService service;
    private Dispute dispute;
    private User admin;
    private User opener;

    @BeforeEach
    void setUp() {
        service = new DisputeResolutionTransactionService(
                disputes, histories, trades, users, audit, notifications);
        admin = user(1L, "admin", UserRole.ADMIN);
        opener = user(7L, "buyer", UserRole.USER);
        User seller = user(8L, "seller", UserRole.USER);
        dispute = new Dispute(transaction, opener, "상품 상태에 대한 분쟁 사유입니다.");
        ReflectionTestUtils.setField(dispute, "id", 9L);
        ReflectionTestUtils.setField(dispute, "createdAt", Instant.parse("2026-01-01T00:00:00Z"));

        when(transaction.getId()).thenReturn(42L);
        when(transaction.getBuyer()).thenReturn(opener);
        when(transaction.getSeller()).thenReturn(seller);
        when(disputes.findById(9L)).thenReturn(Optional.of(dispute));
        when(disputes.findByIdForUpdate(9L)).thenReturn(Optional.of(dispute));
        when(users.findById(1L)).thenReturn(Optional.of(admin));
        when(histories.findTopByTransactionIdAndToStatusOrderByIdDesc(42L, TradeStatus.DISPUTED))
                .thenReturn(Optional.of(disputedHistory));
        when(disputedHistory.getFromStatus()).thenReturn(TradeStatus.PAID);
        when(trades.requireLocked(42L)).thenReturn(transaction);
    }

    @Test
    void resumeRestoresTheStatusImmediatelyBeforeTheDispute() {
        var preparation = service.prepare(9L, 1L, "RESUME");

        var response = service.complete(preparation, 1L, "기존 결제 완료 상태로 거래를 재개합니다.");

        assertThat(preparation.previousStatus()).isEqualTo(TradeStatus.PAID);
        assertThat(response.status()).isEqualTo("RESOLVED");
        verify(trades).transition(
                transaction,
                TradeStatus.PAID,
                admin,
                "기존 결제 완료 상태로 거래를 재개합니다.");
        verify(audit).record(
                admin,
                "DISPUTE_RESUME",
                "DISPUTE",
                9L,
                "기존 결제 완료 상태로 거래를 재개합니다.",
                "OPEN",
                "RESOLVED");
    }

    @Test
    void completeFinishesTheTradeAndMarksReservedProductSold() {
        when(transaction.getProduct()).thenReturn(product);
        when(product.getSaleStatus()).thenReturn(SaleStatus.RESERVED);
        var preparation = service.prepare(9L, 1L, "COMPLETE");

        service.complete(preparation, 1L, "구매 확정으로 거래를 완료합니다.");

        verify(trades).transition(
                transaction,
                TradeStatus.COMPLETED,
                admin,
                "구매 확정으로 거래를 완료합니다.");
        verify(product).changeSaleStatus(SaleStatus.SOLD);
    }

    @Test
    void refundResolutionRequiresProviderRefundToFinishFirst() {
        when(transaction.getStatus()).thenReturn(TradeStatus.DISPUTED, TradeStatus.REFUNDED);
        var preparation = service.prepare(9L, 1L, "REFUND");

        assertThatThrownBy(() -> service.complete(preparation, 1L, "환불 처리합니다."))
                .isInstanceOf(BusinessException.class);
        assertThat(dispute.getStatus()).isEqualTo("OPEN");

        var response = service.complete(preparation, 1L, "환불 처리합니다.");

        assertThat(response.status()).isEqualTo("RESOLVED");
        verify(trades, never()).transition(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                anyString());
    }

    private User user(Long id, String loginId, UserRole role) {
        User user = new User(
                loginId + "@example.com",
                loginId,
                "encoded-password",
                loginId + "-nickname",
                role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
