package com.tinysecondhand.marketplace.report.repository;

import com.tinysecondhand.marketplace.report.entity.Dispute;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DisputeRepository extends JpaRepository<Dispute, Long> {
    List<Dispute> findAllByStatusOrderByCreatedAtAsc(String status);
}
