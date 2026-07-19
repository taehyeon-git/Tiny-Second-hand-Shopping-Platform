package com.tinysecondhand.marketplace.report.repository;

import com.tinysecondhand.marketplace.report.entity.ReportAttachment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportAttachmentRepository extends JpaRepository<ReportAttachment, Long> {
    List<ReportAttachment> findAllByReportIdOrderByCreatedAtAsc(Long reportId);
    long countByReportId(Long reportId);
    boolean existsByStorageKey(String storageKey);
}
