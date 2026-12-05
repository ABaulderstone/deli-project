package com.deli.backend.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service

public class EmailService {

    private final JavaMailSender mailSender;
    private final String resetPasswordUrl;
    private final String fromAddress;

    public EmailService(JavaMailSender mailSender,
            @Value("${app.frontend.reset-password-url}") String resetPasswordUrl,
            @Value("${app.mail.from}") String fromAddress) {
        this.mailSender = mailSender;
        this.resetPasswordUrl = resetPasswordUrl;
        this.fromAddress = fromAddress;
    }

    public void sendPasswordResetEmail(String toEmail, String rawToken) {
        String link = resetPasswordUrl + "?token=" + rawToken;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setFrom(fromAddress);
        message.setSubject("Reset your password");
        message.setText("""
                You requested a password reset.

                Click the link below to reset your password. This link expires in 30 minutes.

                %s

                If you didn't request this, you can safely ignore this email.
                """.formatted(link));

        mailSender.send(message);
    }
}
