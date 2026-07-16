package com.tinysecondhand.marketplace.admin.controller;

import com.tinysecondhand.marketplace.admin.dto.AdminDtos;
import com.tinysecondhand.marketplace.admin.service.AdminService;
import com.tinysecondhand.marketplace.announcement.service.AnnouncementService;
import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.report.dto.ReportDtos;
import com.tinysecondhand.marketplace.report.service.ReportService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService admin;
    private final ReportService reports;
    private final AnnouncementService announcements;

    public AdminController(
            AdminService admin, ReportService reports, AnnouncementService announcements) {
        this.admin = admin;
        this.reports = reports;
        this.announcements = announcements;
    }

    @GetMapping("/dashboard")
    public AdminDtos.Dashboard dashboard() {
        return admin.dashboard();
    }

    @GetMapping("/users")
    public Page<AdminDtos.UserSummary> users(
            @RequestParam(defaultValue = "") String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return admin.users(query, page, size);
    }

    @GetMapping("/products")
    public Page<AdminDtos.ProductSummary> products(
            @RequestParam(defaultValue = "") String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return admin.products(query, page, size);
    }

    @PostMapping("/users/{userId}/sanctions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sanction(
            @PathVariable Long userId,
            @Valid @RequestBody AdminDtos.SanctionRequest request) {
        admin.sanction(CurrentUser.require().id(), userId, request);
    }

    @PostMapping("/products/{productId}/moderation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void moderateProduct(
            @PathVariable Long productId,
            @Valid @RequestBody AdminDtos.ProductModerationRequest request) {
        admin.moderateProduct(CurrentUser.require().id(), productId, request);
    }

    @GetMapping("/reports")
    public List<ReportDtos.ReportResponse> pendingReports() {
        return reports.pending();
    }

    @PostMapping("/reports/{reportId}/resolve")
    public ReportDtos.ReportResponse resolveReport(
            @PathVariable Long reportId,
            @Valid @RequestBody ReportDtos.ResolveRequest request) {
        return reports.resolve(reportId, CurrentUser.require().id(), request);
    }

    @GetMapping("/disputes")
    public List<ReportDtos.DisputeResponse> disputes() {
        return reports.openDisputes();
    }

    @PostMapping("/disputes/{disputeId}/resolve")
    public ReportDtos.DisputeResponse resolveDispute(
            @PathVariable Long disputeId,
            @Valid @RequestBody ReportDtos.ResolveDisputeRequest request) {
        return reports.resolveDispute(disputeId, CurrentUser.require().id(), request);
    }

    @GetMapping("/transactions")
    public Page<AdminDtos.TransactionSummary> transactions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return admin.transactions(page, size);
    }

    @GetMapping("/payments")
    public Page<AdminDtos.PaymentSummary> payments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return admin.payments(page, size);
    }

    @GetMapping("/refunds")
    public Page<AdminDtos.RefundSummary> refunds(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return admin.refunds(page, size);
    }

    @GetMapping("/reviews")
    public Page<AdminDtos.ReviewSummary> reviews(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return admin.reviews(page, size);
    }

    @PostMapping("/reviews/{reviewId}/moderation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void moderateReview(
            @PathVariable Long reviewId,
            @Valid @RequestBody AdminDtos.ModerationRequest request) {
        admin.moderateReview(CurrentUser.require().id(), reviewId, request);
    }

    @GetMapping("/public-chat/channels")
    public List<AdminDtos.PublicChannelSummary> publicChannels() {
        return admin.publicChannels();
    }

    @PostMapping("/public-chat/channels/{channelId}/moderation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void moderatePublicChannel(
            @PathVariable Long channelId,
            @Valid @RequestBody AdminDtos.ModerationRequest request) {
        admin.moderatePublicChannel(CurrentUser.require().id(), channelId, request);
    }

    @GetMapping("/public-chat/messages")
    public Page<AdminDtos.PublicMessageSummary> publicMessages(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return admin.publicMessages(page, size);
    }

    @PostMapping("/public-chat/messages/{messageId}/moderation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePublicMessage(
            @PathVariable Long messageId,
            @Valid @RequestBody AdminDtos.ModerationRequest request) {
        admin.deletePublicMessage(CurrentUser.require().id(), messageId, request);
    }

    @GetMapping("/keywords")
    public List<AdminDtos.KeywordResponse> keywords() {
        return admin.keywords();
    }

    @PostMapping("/keywords")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminDtos.KeywordResponse createKeyword(
            @Valid @RequestBody AdminDtos.KeywordRequest request) {
        return admin.createKeyword(CurrentUser.require().id(), request);
    }

    @PutMapping("/keywords/{id}")
    public AdminDtos.KeywordResponse updateKeyword(
            @PathVariable Long id,
            @Valid @RequestBody AdminDtos.KeywordRequest request) {
        return admin.updateKeyword(CurrentUser.require().id(), id, request);
    }

    @GetMapping("/announcements")
    public List<AnnouncementService.Response> announcements() {
        return announcements.visible();
    }

    @PostMapping("/announcements")
    @ResponseStatus(HttpStatus.CREATED)
    public AnnouncementService.Response createAnnouncement(
            @Valid @RequestBody AnnouncementService.Request request) {
        return announcements.create(CurrentUser.require().id(), request);
    }

    @PutMapping("/announcements/{id}")
    public AnnouncementService.Response updateAnnouncement(
            @PathVariable Long id,
            @Valid @RequestBody AnnouncementService.Request request) {
        return announcements.update(id, CurrentUser.require().id(), request);
    }

    @DeleteMapping("/announcements/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAnnouncement(@PathVariable Long id) {
        announcements.delete(id, CurrentUser.require().id());
    }

    @GetMapping("/audit-logs")
    public Page<AdminDtos.AuditResponse> auditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return admin.auditLogs(page, size);
    }
}
