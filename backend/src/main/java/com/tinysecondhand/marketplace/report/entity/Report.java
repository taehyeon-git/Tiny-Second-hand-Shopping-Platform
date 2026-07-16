package com.tinysecondhand.marketplace.report.entity;

import com.tinysecondhand.marketplace.common.entity.BaseEntity;
import com.tinysecondhand.marketplace.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "reports")
public class Report extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id")
    private User reporter;

    @Column(name = "target_type", nullable = false, length = 30)
    private String targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "report_type", nullable = false, length = 50)
    private String reportType;

    @Column(nullable = false, length = 2000)
    private String reason;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "risk_score", nullable = false)
    private int riskScore;

    @Column(length = 2000)
    private String resolution;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by")
    private User resolvedBy;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected Report() {}

    public Report(
            User reporter,
            String targetType,
            Long targetId,
            String reportType,
            String reason,
            int riskScore) {
        this.reporter = reporter;
        this.targetType = targetType;
        this.targetId = targetId;
        this.reportType = reportType;
        this.reason = reason;
        this.riskScore = riskScore;
        this.status = "PENDING";
    }

    public void resolve(User admin, boolean approved, String resolution) {
        this.status = approved ? "APPROVED" : "REJECTED";
        this.resolvedBy = admin;
        this.resolution = resolution;
        this.resolvedAt = Instant.now();
    }

    public Long getId() { return id; }
    public User getReporter() { return reporter; }
    public String getTargetType() { return targetType; }
    public Long getTargetId() { return targetId; }
    public String getReportType() { return reportType; }
    public String getReason() { return reason; }
    public String getStatus() { return status; }
    public int getRiskScore() { return riskScore; }
    public String getResolution() { return resolution; }
    public User getResolvedBy() { return resolvedBy; }
}
