package com.tinysecondhand.marketplace.announcement.repository;

import com.tinysecondhand.marketplace.announcement.entity.Announcement;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {
    @Query("""
            select a from Announcement a
            where a.deletedAt is null
              and (a.visibleFrom is null or a.visibleFrom <= :now)
              and (a.visibleUntil is null or a.visibleUntil >= :now)
            order by a.pinned desc, a.createdAt desc
            """)
    List<Announcement> findVisible(@Param("now") Instant now);
}
