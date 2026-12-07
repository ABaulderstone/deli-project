package com.deli.backend.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service

public class EmailService {

    private final JavaMailSender mailSender;
    private final String resetPasswordUrl;
    private final String confirmRecoveryEmailUrl;
    private final String fromAddress;

    public EmailService(JavaMailSender mailSender,
            @Value("${app.frontend.reset-password-url}") String resetPasswordUrl,
            @Value("${app.frontend.confirm-recovery-email-url}") String confirmRecoveryEmailUrl,
            @Value("${app.mail.from}") String fromAddress) {
        this.mailSender = mailSender;
        this.resetPasswordUrl = resetPasswordUrl;
        this.confirmRecoveryEmailUrl = confirmRecoveryEmailUrl;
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

    /**
     * The welcome email for an invited account: the same reset-password page sets the first
     * password (the {@code welcome=1} flag lets the CRM word it as "Set your password").
     */
    public void sendInviteEmail(String toEmail, String name, String rawToken) {
        String link = resetPasswordUrl + "?token=" + rawToken + "&welcome=1";

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setFrom(fromAddress);
        message.setSubject("You've been invited to Deli CRM");
        message.setText("""
                Hi %s,

                You've been given an account on Deli CRM. Choose your password to sign in:

                %s

                This link expires in 3 days. If it has expired, ask your admin to send a new invite.
                """.formatted(name, link));

        mailSender.send(message);
    }

    /**
     * Sent to a newly set recovery email. Until its owner follows the link, "Forgot password?" won't
     * send anything there. Names the person, not the sign-in address, in case it went to a stranger.
     */
    public void sendRecoveryEmailConfirmation(String toEmail, String name, String rawToken) {
        String link = confirmRecoveryEmailUrl + "?token=" + rawToken;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setFrom(fromAddress);
        message.setSubject("Confirm your recovery email for Deli CRM");
        message.setText("""
                Hi %s,

                This address was added as the recovery email for a Deli CRM account. Confirm it, so a
                password reset link can be sent here if you ever lose access to your sign-in email:

                %s

                This link expires in 3 days. If you weren't expecting this email, ignore it: the address
                won't be used.
                """.formatted(name, link));

        mailSender.send(message);
    }

    /**
     * Tells the sign-in address its password was changed from the profile. Every other session has
     * already ended; this is the owner's chance to notice a change they didn't make.
     */
    public void sendPasswordChangedNotice(String toEmail, String name) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setFrom(fromAddress);
        message.setSubject("Your Deli CRM password was changed");
        message.setText("""
                Hi %s,

                The password for your Deli CRM account was just changed, and you were signed out on
                every other device.

                If this wasn't you, use "Forgot password?" on the sign-in page straight away, and tell
                your admin.
                """.formatted(name));

        mailSender.send(message);
    }

    /**
     * Tells the sign-in address its recovery email was set, changed or removed ({@code newAddress}
     * null). A recovery email is a way back into the account, so a change the owner didn't make
     * matters.
     */
    public void sendRecoveryEmailChangedNotice(String toEmail, String name, String newAddress) {
        String change = newAddress == null
                ? "The recovery email was removed from your Deli CRM account."
                : "The recovery email for your Deli CRM account was set to " + newAddress
                        + ". It won't be used until it's confirmed from the link sent there.";

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(toEmail);
        message.setFrom(fromAddress);
        message.setSubject("Your Deli CRM recovery email was changed");
        message.setText("""
                Hi %s,

                %s

                If this wasn't you, change your password from your profile (or use "Forgot password?"
                on the sign-in page), and tell your admin.
                """.formatted(name, change));

        mailSender.send(message);
    }
}
