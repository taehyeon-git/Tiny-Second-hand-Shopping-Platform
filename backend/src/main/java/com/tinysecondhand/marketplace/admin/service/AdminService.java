package com.tinysecondhand.marketplace.admin.service;

import com.tinysecondhand.marketplace.admin.dto.AdminDtos;
import com.tinysecondhand.marketplace.admin.entity.ProhibitedKeyword;
import com.tinysecondhand.marketplace.admin.repository.ProhibitedKeywordRepository;
import com.tinysecondhand.marketplace.audit.repository.AuditLogRepository;
import com.tinysecondhand.marketplace.audit.service.AuditService;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.common.security.UserSessionService;
import com.tinysecondhand.marketplace.notification.service.NotificationService;
import com.tinysecondhand.marketplace.payment.entity.PaymentStatus;
import com.tinysecondhand.marketplace.payment.repository.PaymentRepository;
import com.tinysecondhand.marketplace.payment.repository.RefundRepository;
import com.tinysecondhand.marketplace.review.repository.ReviewRepository;
import com.tinysecondhand.marketplace.review.service.ReviewService;
import com.tinysecondhand.marketplace.chat.repository.PublicChatChannelRepository;
import com.tinysecondhand.marketplace.chat.repository.PublicChatMessageRepository;
import com.tinysecondhand.marketplace.product.entity.Product;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.product.repository.ProductRepository;
import com.tinysecondhand.marketplace.report.repository.ReportRepository;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.repository.TradeTransactionRepository;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.entity.UserStatus;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {
    private final UserRepository users;
    private final ProductRepository products;
    private final TradeTransactionRepository transactions;
    private final PaymentRepository payments;
    private final ReportRepository reports;
    private final ProhibitedKeywordRepository keywords;
    private final AuditLogRepository auditLogs;
    private final AuditService audit;
    private final RefundRepository refunds;
    private final ReviewRepository reviews;
    private final ReviewService reviewService;
    private final PublicChatChannelRepository publicChannels;
    private final PublicChatMessageRepository publicMessages;
    private final JdbcTemplate jdbc;
    private final UserSessionService sessions;
    private final NotificationService notifications;
    private static final Set<TradeStatus> ACTIVE_PRODUCT_TRADES = Set.of(
            TradeStatus.PAYMENT_PENDING, TradeStatus.PAID, TradeStatus.PREPARING_SHIPMENT,
            TradeStatus.SHIPPED, TradeStatus.DIRECT_MEETING_PENDING, TradeStatus.DELIVERED,
            TradeStatus.PURCHASE_CONFIRMED, TradeStatus.CANCEL_REQUESTED,
            TradeStatus.REFUND_REQUESTED, TradeStatus.DISPUTED);

    public AdminService(
            UserRepository users,
            ProductRepository products,
            TradeTransactionRepository transactions,
            PaymentRepository payments,
            ReportRepository reports,
            ProhibitedKeywordRepository keywords,
            AuditLogRepository auditLogs,
            AuditService audit,
            RefundRepository refunds,
            ReviewRepository reviews,
            ReviewService reviewService,
            PublicChatChannelRepository publicChannels,
            PublicChatMessageRepository publicMessages,
            JdbcTemplate jdbc,
            UserSessionService sessions,
            NotificationService notifications) {
        this.users = users;
        this.products = products;
        this.transactions = transactions;
        this.payments = payments;
        this.reports = reports;
        this.keywords = keywords;
        this.auditLogs = auditLogs;
        this.audit = audit;
        this.refunds = refunds;
        this.reviews = reviews;
        this.reviewService = reviewService;
        this.publicChannels = publicChannels;
        this.publicMessages = publicMessages;
        this.jdbc = jdbc;
        this.sessions = sessions;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public AdminDtos.Dashboard dashboard() {
        return new AdminDtos.Dashboard(
                users.count(),
                users.countByStatus(UserStatus.ACTIVE),
                users.countByStatus(UserStatus.SUSPENDED) + users.countByStatus(UserStatus.BANNED),
                products.count(),
                products.countBySaleStatus(SaleStatus.ON_SALE),
                products.countBySaleStatus(SaleStatus.SOLD),
                transactions.countByStatus(TradeStatus.REQUESTED),
                transactions.countByStatus(TradeStatus.COMPLETED),
                payments.countByStatus(PaymentStatus.PAID),
                payments.countByStatus(PaymentStatus.FAILED),
                reports.count(),
                reports.countByStatus("PENDING"));
    }

    @Transactional(readOnly = true)
    public Page<AdminDtos.UserSummary> users(String query, int page, int size) {
        return users.searchAdmin(
                        query == null ? "" : query.trim(),
                        PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100))))
                .map(user -> new AdminDtos.UserSummary(
                        user.getId(),
                        user.getEmail(),
                        user.getLoginId(),
                        user.getNickname(),
                        user.getRole().name(),
                        user.getStatus().name(),
                        user.getLastLoginAt(),
                        user.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public Page<AdminDtos.ProductSummary> products(String query, int page, int size) {
        return products.searchAdmin(
                        query == null ? "" : query.trim(),
                        PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100))))
                .map(product -> new AdminDtos.ProductSummary(
                        product.getId(),
                        product.getTitle(),
                        product.getSeller().getNickname(),
                        product.getPrice(),
                        product.getSaleStatus().name(),
                        product.getHiddenReason(),
                        product.getCreatedAt()));
    }

    @Transactional
    public void sanction(Long adminId, Long userId, AdminDtos.SanctionRequest request) {
        User admin = requireUser(adminId);
        User target = requireUser(userId);
        String before = target.getStatus().name();
        switch (request.action().toUpperCase()) {
            case "WARN" -> { }
            case "SUSPEND" -> target.suspend();
            case "BAN" -> target.ban();
            case "ACTIVATE" -> target.activate();
            default -> throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        audit.record(admin, "USER_" + request.action().toUpperCase(), "USER", userId,
                request.reason(), before, target.getStatus().name());
        jdbc.update("""
                insert into user_sanctions
                (user_id, sanction_type, reason, starts_at, ends_at, created_by)
                values (?, ?, ?, current_timestamp,
                    case when ? = 'SUSPEND' then current_timestamp + interval '7 days' else null end, ?)
                """, userId, request.action().toUpperCase(), request.reason(),
                request.action().toUpperCase(), adminId);
        if (target.getStatus() != UserStatus.ACTIVE) {
            sessions.revokeAllAfterCommit(target.getLoginId());
        }
    }

    @Transactional(readOnly = true)
    public Page<AdminDtos.TransactionSummary> transactions(int page, int size) {
        return transactions.findAll(page(page, size)).map(transaction -> new AdminDtos.TransactionSummary(
                transaction.getId(), transaction.getProduct().getTitle(),
                transaction.getBuyer().getNickname(), transaction.getSeller().getNickname(),
                transaction.getStatus().name(), transaction.getAgreedPrice(),
                transaction.getTradeMethod().name(), transaction.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public Page<AdminDtos.PaymentSummary> payments(int page, int size) {
        return payments.findAll(page(page, size)).map(payment -> new AdminDtos.PaymentSummary(
                payment.getId(), payment.getTransaction().getId(), payment.getProvider(),
                payment.getProviderPaymentId(), payment.getAmount(), payment.getStatus().name(),
                payment.getPaidAt(), payment.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public Page<AdminDtos.RefundSummary> refunds(int page, int size) {
        return refunds.findAll(page(page, size)).map(refund -> new AdminDtos.RefundSummary(
                refund.getId(), refund.getPayment().getId(), refund.getAmount(), refund.getStatus(),
                refund.getReason(), refund.getProviderRefundId(), refund.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public Page<AdminDtos.ReviewSummary> reviews(int page, int size) {
        return reviews.findAll(page(page, size)).map(review -> new AdminDtos.ReviewSummary(
                review.getId(), review.getTransaction().getId(), review.getReviewer().getNickname(),
                review.getReviewee().getNickname(), review.getRating(), review.getContent(),
                review.isVisible(), review.getCreatedAt()));
    }

    @Transactional
    public void moderateReview(Long adminId, Long reviewId, AdminDtos.ModerationRequest request) {
        reviewService.moderate(reviewId, request.action());
        audit.record(requireUser(adminId), "REVIEW_" + request.action().toUpperCase(),
                "REVIEW", reviewId, request.reason(), null, request.action().toUpperCase());
    }

    @Transactional(readOnly = true)
    public List<AdminDtos.PublicChannelSummary> publicChannels() {
        return publicChannels.findAll(Sort.by("id")).stream().map(channel ->
                new AdminDtos.PublicChannelSummary(channel.getId(), channel.getChannelType(),
                        channel.getReferenceKey(), channel.getName(), channel.isLocked())).toList();
    }

    @Transactional(readOnly = true)
    public Page<AdminDtos.PublicMessageSummary> publicMessages(int page, int size) {
        return publicMessages.findAll(page(page, size)).map(message ->
                new AdminDtos.PublicMessageSummary(message.getId(), message.getChannel().getId(),
                        message.getChannel().getName(),
                        message.getSender() == null ? "운영자" : message.getSender().getNickname(),
                        message.getContent(), message.getCreatedAt()));
    }

    @Transactional
    public void moderatePublicChannel(Long adminId, Long channelId, AdminDtos.ModerationRequest request) {
        var channel = publicChannels.findById(channelId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        boolean before = channel.isLocked();
        if ("LOCK".equalsIgnoreCase(request.action())) channel.setLocked(true);
        else if ("UNLOCK".equalsIgnoreCase(request.action())) channel.setLocked(false);
        else throw new BusinessException(ErrorCode.INVALID_REQUEST);
        audit.record(requireUser(adminId), "PUBLIC_CHANNEL_" + request.action().toUpperCase(),
                "PUBLIC_CHANNEL", channelId, request.reason(), String.valueOf(before), String.valueOf(channel.isLocked()));
    }

    @Transactional
    public void deletePublicMessage(Long adminId, Long messageId, AdminDtos.ModerationRequest request) {
        if (!"DELETE".equalsIgnoreCase(request.action())) throw new BusinessException(ErrorCode.INVALID_REQUEST);
        var message = publicMessages.findById(messageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        message.delete();
        audit.record(requireUser(adminId), "PUBLIC_MESSAGE_DELETE", "PUBLIC_MESSAGE",
                messageId, request.reason(), "VISIBLE", "DELETED");
    }

    @Transactional
    public void moderateProduct(
            Long adminId, Long productId, AdminDtos.ProductModerationRequest request) {
        User admin = requireUser(adminId);
        Product product = products.findById(productId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        String before = product.getSaleStatus().name();
        switch (request.action().toUpperCase()) {
            case "HIDE" -> product.hide(request.reason());
            case "UNHIDE" -> {
                if (product.getSaleStatus() != SaleStatus.HIDDEN) {
                    throw new BusinessException(ErrorCode.INVALID_STATE);
                }
                product.changeSaleStatus(SaleStatus.ON_SALE);
            }
            case "DELETE" -> product.changeSaleStatus(SaleStatus.DELETED);
            default -> throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        audit.record(admin, "PRODUCT_" + request.action().toUpperCase(), "PRODUCT", productId,
                request.reason(), before, product.getSaleStatus().name());
        if ("HIDE".equalsIgnoreCase(request.action())) {
            transactions.findAllByProductIdAndStatusIn(productId, ACTIVE_PRODUCT_TRADES)
                    .forEach(transaction -> {
                        String target = "/transactions/" + transaction.getId();
                        notifications.send(transaction.getBuyer().getId(), "PRODUCT_MODERATED",
                                "거래 상품이 운영 정책에 따라 숨김 처리되었습니다.", request.reason(), target);
                        notifications.send(transaction.getSeller().getId(), "PRODUCT_MODERATED",
                                "거래 상품이 운영 정책에 따라 숨김 처리되었습니다.", request.reason(), target);
                    });
        }
    }

    @Transactional(readOnly = true)
    public List<AdminDtos.KeywordResponse> keywords() {
        return keywords.findAll().stream().map(this::map).toList();
    }

    @Transactional
    public AdminDtos.KeywordResponse createKeyword(
            Long adminId, AdminDtos.KeywordRequest request) {
        ProhibitedKeyword saved = keywords.save(new ProhibitedKeyword(request.keyword(), request.severity()));
        saved.update(request.severity(), request.enabled());
        audit.record(requireUser(adminId), "KEYWORD_CREATE", "PROHIBITED_KEYWORD", saved.getId(),
                null, null, request.keyword());
        return map(saved);
    }

    @Transactional
    public AdminDtos.KeywordResponse updateKeyword(
            Long adminId, Long id, AdminDtos.KeywordRequest request) {
        ProhibitedKeyword keyword = keywords.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        String before = keyword.getSeverity() + ":" + keyword.isEnabled();
        keyword.update(request.severity(), request.enabled());
        audit.record(requireUser(adminId), "KEYWORD_UPDATE", "PROHIBITED_KEYWORD", id,
                null, before, request.severity() + ":" + request.enabled());
        return map(keyword);
    }

    @Transactional(readOnly = true)
    public Page<AdminDtos.AuditResponse> auditLogs(int page, int size) {
        return auditLogs.findAllByOrderByCreatedAtDesc(PageRequest.of(
                        Math.max(0, page), Math.max(1, Math.min(size, 100))))
                .map(log -> new AdminDtos.AuditResponse(
                        log.getId(),
                        log.getActor() == null ? null : log.getActor().getId(),
                        log.getAction(),
                        log.getTargetType(),
                        log.getTargetId(),
                        log.getReason(),
                        log.getBeforeState(),
                        log.getAfterState(),
                        log.getCreatedAt()));
    }

    private User requireUser(Long id) {
        return users.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private AdminDtos.KeywordResponse map(ProhibitedKeyword keyword) {
        return new AdminDtos.KeywordResponse(
                keyword.getId(), keyword.getKeyword(), keyword.getSeverity(), keyword.isEnabled());
    }

    private PageRequest page(int page, int size) {
        return PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)),
                Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}
