package com.tinysecondhand.marketplace.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

@Service
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "smtp")
public class SmtpEmailService implements EmailService {
    private final JavaMailSender mailSender;
    private final String resetBaseUrl;

    public SmtpEmailService(
            JavaMailSender mailSender,
            @Value("${app.mail.reset-base-url}") String resetBaseUrl) {
        this.mailSender = mailSender;
        this.resetBaseUrl = resetBaseUrl;
    }

    @Override
    public void sendPasswordReset(String recipient, String resetToken) {
        String link = UriComponentsBuilder.fromUriString(resetBaseUrl)
                .queryParam("token", resetToken)
                .build()
                .toUriString();
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(recipient);
        message.setSubject("[다시마켓] 비밀번호 재설정");
        message.setText("30분 안에 다음 링크에서 비밀번호를 재설정하세요.\n\n" + link);
        mailSender.send(message);
    }
}
