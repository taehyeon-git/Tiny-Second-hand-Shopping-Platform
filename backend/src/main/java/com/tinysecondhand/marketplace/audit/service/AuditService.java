package com.tinysecondhand.marketplace.audit.service;

import com.tinysecondhand.marketplace.audit.entity.AuditLog;
import com.tinysecondhand.marketplace.audit.repository.AuditLogRepository;
import com.tinysecondhand.marketplace.user.entity.User;
import org.springframework.stereotype.Service;

@Service
public class AuditService {
    private final AuditLogRepository logs;

    public AuditService(AuditLogRepository logs) {
        this.logs = logs;
    }

    public void record(
            User actor,
            String action,
            String targetType,
            Long targetId,
            String reason,
            String before,
            String after) {
        logs.save(new AuditLog(
                actor, action, targetType, targetId, reason, before, after, null, null));
    }
}
