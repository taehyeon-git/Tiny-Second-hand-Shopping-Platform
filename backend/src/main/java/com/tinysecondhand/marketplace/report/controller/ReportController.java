package com.tinysecondhand.marketplace.report.controller;

import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.user.entity.UserRole;
import com.tinysecondhand.marketplace.report.dto.ReportDtos;
import com.tinysecondhand.marketplace.report.service.ReportService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReportDtos.ReportResponse create(@Valid @RequestBody ReportDtos.ReportRequest request) {
        return reports.create(CurrentUser.require().id(), request);
    }

    @GetMapping
    public List<ReportDtos.ReportResponse> mine() {
        return reports.mine(CurrentUser.require().id());
    }

    @PostMapping("/{reportId}/attachments")
    @ResponseStatus(HttpStatus.CREATED)
    public ReportDtos.AttachmentResponse attach(
            @PathVariable Long reportId, @RequestParam MultipartFile file) {
        return reports.attach(reportId, CurrentUser.require().id(), file);
    }

    @GetMapping("/attachments/{attachmentId}")
    public ResponseEntity<byte[]> attachment(@PathVariable Long attachmentId) {
        var principal = CurrentUser.require();
        var attachment = reports.attachment(
                attachmentId, principal.id(), principal.role() == UserRole.ADMIN);
        String filename = "report-attachment-" + attachment.id() + "." + attachment.extension();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(attachment.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .body(attachment.bytes());
    }
}
