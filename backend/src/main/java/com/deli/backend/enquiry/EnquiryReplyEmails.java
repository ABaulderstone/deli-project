package com.deli.backend.enquiry;

import java.io.UnsupportedEncodingException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.stream.Collectors;

import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import com.deli.backend.common.exceptions.ServiceUnavailableException;
import com.deli.backend.enquiry.entities.Enquiry;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * The email a reply from the CRM sends: from {@code enquiries@} (so the customer's answer reaches the
 * shop's inbox) to the customer, plain text, with the signature and their original message quoted.
 */
@Component
public class EnquiryReplyEmails {

    private static final DateTimeFormatter RECEIVED = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);

    private final JavaMailSender mailSender;
    private final EnquiryReplyProperties properties;

    public EnquiryReplyEmails(JavaMailSender mailSender, EnquiryReplyProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    public record ReplyEmail(String subject, String text) {
    }

    /** Sends it, or throws {@link ServiceUnavailableException} (503) if the mail server refuses. */
    public void send(Enquiry enquiry, String body) {
        ReplyEmail email = compose(enquiry, body, properties.signature(), properties.timeZone());
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(properties.from(), properties.fromName());
            helper.setTo(enquiry.getEmail());
            helper.setSubject(email.subject());
            helper.setText(email.text(), false);
            mailSender.send(message);
        } catch (MailException | MessagingException | UnsupportedEncodingException e) {
            throw new ServiceUnavailableException("The reply couldn't be sent. Try again in a moment.");
        }
    }

    /** The subject and text, without sending (pure, for tests). */
    static ReplyEmail compose(Enquiry enquiry, String body, String signature, ZoneId zone) {
        String quoted = enquiry.getMessage().lines().map(line -> line.isEmpty() ? ">" : "> " + line)
                .collect(Collectors.joining("\n"));
        String text = body + "\n\n--\n" + signature.strip() + "\n\n"
                + "On " + RECEIVED.format(enquiry.getReceivedAt().atZone(zone)) + ", " + enquiry.getName() + " wrote:\n"
                + quoted + "\n";
        return new ReplyEmail("Re: your enquiry (" + enquiry.getType() + ")", text);
    }
}
