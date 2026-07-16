package com.tinysecondhand.marketplace.auth.controller;

import com.tinysecondhand.marketplace.auth.service.MockEmailService;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Profile("dev")
@RestController
@RequestMapping("/api/dev/mailbox")
public class DevMailboxController {
    private final MockEmailService mail;

    public DevMailboxController(MockEmailService mail) {
        this.mail = mail;
    }

    @GetMapping("/{email}")
    public MockEmailService.MailboxMessage latest(@PathVariable String email) {
        MockEmailService.MailboxMessage message = mail.latest(email);
        if (message == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        return message;
    }
}
