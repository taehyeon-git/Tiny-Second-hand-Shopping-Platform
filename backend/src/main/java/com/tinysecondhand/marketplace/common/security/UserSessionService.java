package com.tinysecondhand.marketplace.common.security;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class UserSessionService {
    private static final Logger log = LoggerFactory.getLogger(UserSessionService.class);
    private final FindByIndexNameSessionRepository<? extends Session> sessions;

    public UserSessionService(FindByIndexNameSessionRepository<? extends Session> sessions) {
        this.sessions = sessions;
    }

    public void revokeAllAfterCommit(String principalName) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    revokeAll(principalName);
                }
            });
            return;
        }
        revokeAll(principalName);
    }

    public void revokeAll(String principalName) {
        try {
            Map<String, ? extends Session> active = sessions.findByPrincipalName(principalName);
            active.keySet().forEach(sessions::deleteById);
            if (!active.isEmpty()) {
                log.info("Revoked {} active sessions for account", active.size());
            }
        } catch (RuntimeException exception) {
            log.error("Failed to revoke active sessions for account", exception);
        }
    }
}
