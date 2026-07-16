package com.tinysecondhand.marketplace.admin.repository;

import com.tinysecondhand.marketplace.admin.entity.ProhibitedKeyword;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProhibitedKeywordRepository extends JpaRepository<ProhibitedKeyword, Long> {
    List<ProhibitedKeyword> findAllByEnabledTrue();
}
