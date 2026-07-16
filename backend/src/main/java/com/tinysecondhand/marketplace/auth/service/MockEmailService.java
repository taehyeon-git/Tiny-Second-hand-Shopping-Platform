package com.tinysecondhand.marketplace.auth.service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "console", matchIfMissing = true)
public class MockEmailService implements EmailService {
    private final Map<String, MailboxMessage> mailbox = new ConcurrentHashMap<>();

    @Override
    public void sendPasswordReset(String recipient, String resetToken) {
        mailbox.put(recipient.toLowerCase(), new MailboxMessage(
                recipient, resetToken, Instant.now()));
    }

    public MailboxMessage latest(String recipient) {
        return mailbox.get(recipient.toLowerCase());
    }

    public record MailboxMessage(String recipient, String resetToken, Instant createdAt) {}
}
