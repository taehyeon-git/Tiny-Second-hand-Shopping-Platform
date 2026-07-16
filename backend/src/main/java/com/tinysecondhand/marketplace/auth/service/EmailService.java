package com.tinysecondhand.marketplace.auth.service;

public interface EmailService {
    void sendPasswordReset(String recipient, String resetToken);
}
