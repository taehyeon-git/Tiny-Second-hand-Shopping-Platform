package com.tinysecondhand.marketplace.report.controller;

import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.report.dto.ReportDtos;
import com.tinysecondhand.marketplace.report.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/disputes")
public class DisputeController {
    private final ReportService reports;

    public DisputeController(ReportService reports) {
        this.reports = reports;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReportDtos.DisputeResponse open(@Valid @RequestBody ReportDtos.DisputeRequest request) {
        return reports.openDispute(CurrentUser.require().id(), request);
    }
}
