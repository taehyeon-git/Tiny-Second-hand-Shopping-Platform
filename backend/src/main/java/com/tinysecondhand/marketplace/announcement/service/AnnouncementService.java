package com.tinysecondhand.marketplace.announcement.service;

import com.tinysecondhand.marketplace.announcement.entity.Announcement;
import com.tinysecondhand.marketplace.announcement.repository.AnnouncementRepository;
import com.tinysecondhand.marketplace.audit.service.AuditService;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnnouncementService {
    private final AnnouncementRepository announcements;
    private final UserRepository users;
    private final AuditService audit;

    public AnnouncementService(
            AnnouncementRepository announcements, UserRepository users, AuditService audit) {
        this.announcements = announcements;
        this.users = users;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<Response> visible() {
        return announcements.findVisible(Instant.now()).stream().map(this::map).toList();
    }

    @Transactional
    public Response create(Long adminId, Request request) {
        User admin = requireUser(adminId);
        Announcement saved = announcements.save(new Announcement(
                request.title(), request.content(), request.pinned(),
                request.visibleFrom(), request.visibleUntil(), admin));
        audit.record(admin, "ANNOUNCEMENT_CREATE", "ANNOUNCEMENT", saved.getId(),
                null, null, request.title());
        return map(saved);
    }

    @Transactional
    public Response update(Long id, Long adminId, Request request) {
        User admin = requireUser(adminId);
        Announcement announcement = announcements.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        String before = announcement.getTitle();
        announcement.update(request.title(), request.content(), request.pinned(),
                request.visibleFrom(), request.visibleUntil());
        audit.record(admin, "ANNOUNCEMENT_UPDATE", "ANNOUNCEMENT", id,
                null, before, request.title());
        return map(announcement);
    }

    @Transactional
    public void delete(Long id, Long adminId) {
        Announcement announcement = announcements.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        announcement.delete();
        audit.record(requireUser(adminId), "ANNOUNCEMENT_DELETE", "ANNOUNCEMENT", id,
                null, announcement.getTitle(), "DELETED");
    }

    private User requireUser(Long id) {
        return users.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private Response map(Announcement announcement) {
        return new Response(
                announcement.getId(), announcement.getTitle(), announcement.getContent(),
                announcement.isPinned(), announcement.getVisibleFrom(), announcement.getVisibleUntil(),
                announcement.getCreatedAt());
    }

    public record Request(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 20000) String content,
            boolean pinned,
            Instant visibleFrom,
            Instant visibleUntil) {}

    public record Response(
            Long id,
            String title,
            String content,
            boolean pinned,
            Instant visibleFrom,
            Instant visibleUntil,
            Instant createdAt) {}
}
