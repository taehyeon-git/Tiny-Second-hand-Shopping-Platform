package com.tinysecondhand.marketplace.report.service;

import com.tinysecondhand.marketplace.audit.service.AuditService;
import com.tinysecondhand.marketplace.chat.repository.ChatMessageRepository;
import com.tinysecondhand.marketplace.chat.repository.PublicChatMessageRepository;
import com.tinysecondhand.marketplace.chat.service.ChatService;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.common.security.RateLimitService;
import com.tinysecondhand.marketplace.notification.service.NotificationService;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.product.repository.ProductRepository;
import com.tinysecondhand.marketplace.payment.service.PaymentService;
import com.tinysecondhand.marketplace.report.dto.ReportDtos;
import com.tinysecondhand.marketplace.report.entity.Dispute;
import com.tinysecondhand.marketplace.report.entity.Report;
import com.tinysecondhand.marketplace.report.entity.ReportAttachment;
import com.tinysecondhand.marketplace.report.repository.DisputeRepository;
import com.tinysecondhand.marketplace.report.repository.ReportRepository;
import com.tinysecondhand.marketplace.report.repository.ReportAttachmentRepository;
import com.tinysecondhand.marketplace.storage.ImageUploadService;
import com.tinysecondhand.marketplace.storage.PrivateStorageProvider;
import com.tinysecondhand.marketplace.storage.StorageProvider;
import com.tinysecondhand.marketplace.review.service.ReviewService;
import com.tinysecondhand.marketplace.review.repository.ReviewRepository;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.entity.TradeTransaction;
import com.tinysecondhand.marketplace.trade.service.TradeService;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ReportService {
    private final ReportRepository reports;
    private final DisputeRepository disputes;
    private final ProductRepository products;
    private final UserRepository users;
    private final ReviewService reviews;
    private final TradeService trades;
    private final NotificationService notifications;
    private final AuditService audit;
    private final RateLimitService limits;
    private final ReportAttachmentRepository attachments;
    private final ImageUploadService uploads;
    private final PaymentService payments;
    private final PrivateStorageProvider privateStorage;
    private final StorageProvider publicStorage;
    private final DisputeResolutionTransactionService disputeResolutions;
    private final ChatMessageRepository chatMessages;
    private final PublicChatMessageRepository publicChatMessages;
    private final ReviewRepository reviewRepository;
    private final ChatService chats;
    private static final Set<String> TARGET_TYPES = Set.of(
            "PRODUCT", "USER", "MESSAGE", "PUBLIC_MESSAGE", "REVIEW");
    private static final Set<String> REPORT_TYPES = Set.of(
            "FRAUD_SUSPECTED",
            "FALSE_LISTING",
            "PROHIBITED_ITEM",
            "INAPPROPRIATE_IMAGE",
            "PERSONAL_INFORMATION_EXPOSURE",
            "NO_RESPONSE_AFTER_PAYMENT",
            "ABUSE",
            "HARASSMENT",
            "SPAM",
            "OTHER");

    public ReportService(
            ReportRepository reports,
            DisputeRepository disputes,
            ProductRepository products,
            UserRepository users,
            ReviewService reviews,
            TradeService trades,
            NotificationService notifications,
            AuditService audit,
            RateLimitService limits,
            ReportAttachmentRepository attachments,
            ImageUploadService uploads,
            PaymentService payments,
            PrivateStorageProvider privateStorage,
            StorageProvider publicStorage,
            DisputeResolutionTransactionService disputeResolutions,
            ChatMessageRepository chatMessages,
            PublicChatMessageRepository publicChatMessages,
            ReviewRepository reviewRepository,
            ChatService chats) {
        this.reports = reports;
        this.disputes = disputes;
        this.products = products;
        this.users = users;
        this.reviews = reviews;
        this.trades = trades;
        this.notifications = notifications;
        this.audit = audit;
        this.limits = limits;
        this.attachments = attachments;
        this.uploads = uploads;
        this.payments = payments;
        this.privateStorage = privateStorage;
        this.publicStorage = publicStorage;
        this.disputeResolutions = disputeResolutions;
        this.chatMessages = chatMessages;
        this.publicChatMessages = publicChatMessages;
        this.reviewRepository = reviewRepository;
        this.chats = chats;
    }

    @Transactional
    public ReportDtos.ReportResponse create(Long reporterId, ReportDtos.ReportRequest request) {
        limits.check("report", reporterId.toString(), 10, Duration.ofHours(1));
        String targetType = request.targetType().toUpperCase();
        String reportType = request.reportType().toUpperCase();
        validateTarget(targetType, request.targetId(), reporterId);
        if (!REPORT_TYPES.contains(reportType)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "지원하지 않는 신고 유형입니다.");
        }
        if (reports.existsByReporterIdAndTargetTypeAndTargetId(
                reporterId, targetType, request.targetId())) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 신고한 대상입니다.");
        }
        int risk = riskScore(
                reportType,
                reports.countByTargetTypeAndTargetId(targetType, request.targetId()));
        Report report = reports.save(new Report(
                requireUser(reporterId),
                targetType,
                request.targetId(),
                reportType,
                request.reason().strip(),
                risk));
        if ("PRODUCT".equals(targetType) && risk >= 80) {
            products.findById(request.targetId()).ifPresent(product ->
                    product.hide("신고 누적으로 관리자 검토 대기"));
        }
        notifications.send(
                reporterId, "REPORT_RECEIVED", "신고가 접수되었습니다.",
                "운영팀이 내용을 검토한 뒤 결과를 알려드릴게요.", "/reports");
        return map(report);
    }

    @Transactional(readOnly = true)
    public List<ReportDtos.ReportResponse> mine(Long reporterId) {
        return reports.findAllByReporterIdOrderByCreatedAtDesc(reporterId).stream().map(this::map).toList();
    }

    @Transactional(readOnly = true)
    public List<ReportDtos.ReportResponse> pending() {
        return reports.findAllByStatusOrderByRiskScoreDescCreatedAtAsc("PENDING").stream().map(this::map).toList();
    }

    @Transactional
    public ReportDtos.AttachmentResponse attach(Long reportId, Long reporterId, MultipartFile file) {
        Report report = reports.findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!report.getReporter().getId().equals(reporterId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (!"PENDING".equals(report.getStatus()) || attachments.countByReportId(reportId) >= 5) {
            throw new BusinessException(ErrorCode.INVALID_STATE, "처리 대기 신고에는 증거 이미지를 최대 5장 첨부할 수 있습니다.");
        }
        ImageUploadService.UploadedImage stored = uploads.uploadPrivate(file);
        try {
            ReportAttachment attachment = attachments.saveAndFlush(new ReportAttachment(
                    report, stored.key(), stored.contentType(), stored.size()));
            return map(attachment);
        } catch (RuntimeException exception) {
            privateStorage.delete(stored.key());
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public AttachmentDownload attachment(Long attachmentId, Long viewerId, boolean administrator) {
        ReportAttachment attachment = attachments.findById(attachmentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!administrator && !attachment.getReport().getReporter().getId().equals(viewerId)) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        StorageProvider.StoredObject object = "PRIVATE".equals(attachment.getStorageScope())
                ? privateStorage.get(attachment.getStorageKey())
                : publicStorage.get(attachment.getStorageKey());
        return new AttachmentDownload(
                attachment.getId(), object.bytes(), attachment.getContentType(), extension(attachment.getContentType()));
    }

    @Transactional
    public ReportDtos.ReportResponse resolve(
            Long reportId, Long adminId, ReportDtos.ResolveRequest request) {
        Report report = reports.findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!"PENDING".equals(report.getStatus())) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        User admin = requireUser(adminId);
        String before = report.getStatus();
        report.resolve(admin, request.approved(), request.resolution());
        if (request.approved()) {
            applyAction(report, request.action());
        }
        audit.record(admin, request.approved() ? "REPORT_APPROVE" : "REPORT_REJECT",
                report.getTargetType(), report.getTargetId(), request.resolution(), before, report.getStatus());
        notifications.send(
                report.getReporter().getId(),
                "REPORT_RESOLVED",
                "신고 처리 결과가 등록되었습니다.",
                request.resolution(),
                "/reports");
        return map(report);
    }

    @Transactional
    public ReportDtos.DisputeResponse openDispute(Long actorId, ReportDtos.DisputeRequest request) {
        TradeTransaction transaction = trades.requireLockedParty(request.transactionId(), actorId);
        if (transaction.getStatus() == TradeStatus.COMPLETED
                || transaction.getStatus() == TradeStatus.CANCELLED
                || transaction.getStatus() == TradeStatus.REFUNDED) {
            throw new BusinessException(ErrorCode.INVALID_STATE);
        }
        trades.transition(transaction, TradeStatus.DISPUTED, trades.requireUser(actorId), request.reason());
        Dispute dispute = disputes.save(new Dispute(transaction, trades.requireUser(actorId), request.reason()));
        return map(dispute);
    }

    @Transactional(readOnly = true)
    public List<ReportDtos.DisputeResponse> openDisputes() {
        return disputes.findAllByStatusOrderByCreatedAtAsc("OPEN").stream().map(this::map).toList();
    }

    public ReportDtos.DisputeResponse resolveDispute(
            Long disputeId, Long adminId, ReportDtos.ResolveDisputeRequest request) {
        DisputeResolutionTransactionService.Preparation preparation =
                disputeResolutions.prepare(disputeId, adminId, request.action());
        if (preparation.action().equals("REFUND")) {
            payments.refund(
                    preparation.transactionId(),
                    preparation.refundActorId(),
                    request.resolution());
        } else if (preparation.action().equals("CANCEL")) {
            payments.cancelDisputed(
                    preparation.transactionId(),
                    preparation.refundActorId(),
                    request.resolution());
        }
        return disputeResolutions.complete(preparation, adminId, request.resolution());
    }

    private void applyAction(Report report, String action) {
        String selected = action == null ? "NONE" : action.toUpperCase();
        switch (report.getTargetType()) {
            case "PRODUCT" -> products.findById(report.getTargetId()).ifPresent(product -> {
                if ("HIDE".equals(selected) || "DELETE".equals(selected)) {
                    product.hide(report.getResolution());
                }
            });
            case "USER" -> users.findById(report.getTargetId()).ifPresent(user -> {
                if ("SUSPEND".equals(selected)) user.suspend();
                if ("BAN".equals(selected)) user.ban();
            });
            case "REVIEW" -> {
                if ("HIDE".equals(selected) || "DELETE".equals(selected)) reviews.hide(report.getTargetId());
            }
            default -> { }
        }
    }

    private void validateTarget(String type, Long id, Long reporterId) {
        if (!TARGET_TYPES.contains(type) || id == null || id <= 0) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        boolean exists = switch (type) {
            case "PRODUCT" -> products.existsById(id);
            case "USER" -> users.existsById(id);
            case "MESSAGE" -> chatMessages.findById(id).map(message -> {
                chats.authorizePrivateDestination(reporterId, message.getRoom().getId());
                return true;
            }).orElse(false);
            case "PUBLIC_MESSAGE" -> publicChatMessages.findById(id).map(message -> {
                chats.authorizePublicDestination(reporterId, message.getChannel().getId());
                return true;
            }).orElse(false);
            case "REVIEW" -> reviewRepository.findById(id).filter(review -> review.isVisible()).isPresent();
            default -> false;
        };
        if (!exists) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
    }

    private int riskScore(String type, long previousCount) {
        int base = switch (type.toUpperCase()) {
            case "FRAUD_SUSPECTED", "NO_RESPONSE_AFTER_PAYMENT", "PROHIBITED_ITEM" -> 60;
            case "PERSONAL_INFORMATION_EXPOSURE", "INAPPROPRIATE_IMAGE" -> 45;
            default -> 25;
        };
        return Math.min(100, base + Math.toIntExact(Math.min(previousCount, 4)) * 10);
    }

    private User requireUser(Long id) {
        return users.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private ReportDtos.ReportResponse map(Report report) {
        return new ReportDtos.ReportResponse(
                report.getId(),
                report.getReporter().getId(),
                report.getTargetType(),
                report.getTargetId(),
                report.getReportType(),
                report.getReason(),
                report.getStatus(),
                report.getRiskScore(),
                report.getResolution(),
                attachments.findAllByReportIdOrderByCreatedAtAsc(report.getId()).stream()
                        .map(this::map).toList(),
                report.getCreatedAt());
    }

    private ReportDtos.AttachmentResponse map(ReportAttachment attachment) {
        return new ReportDtos.AttachmentResponse(
                attachment.getId(),
                "/api/reports/attachments/" + attachment.getId(),
                attachment.getContentType(),
                attachment.getSizeBytes(),
                attachment.getCreatedAt());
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

    private String extension(String contentType) {
        return "image/png".equals(contentType) ? "png" : "jpg";
    }

    public record AttachmentDownload(Long id, byte[] bytes, String contentType, String extension) {}
}
