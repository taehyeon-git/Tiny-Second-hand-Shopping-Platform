package com.tinysecondhand.marketplace.report.repository;

import com.tinysecondhand.marketplace.report.entity.Report;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRepository extends JpaRepository<Report, Long> {
    List<Report> findAllByReporterIdOrderByCreatedAtDesc(Long reporterId);
    List<Report> findAllByStatusOrderByRiskScoreDescCreatedAtAsc(String status);
    long countByTargetTypeAndTargetId(String targetType, Long targetId);
    boolean existsByReporterIdAndTargetTypeAndTargetId(
            Long reporterId, String targetType, Long targetId);
    long countByStatus(String status);
}
