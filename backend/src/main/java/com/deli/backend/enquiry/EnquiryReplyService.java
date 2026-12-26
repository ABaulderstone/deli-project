package com.deli.backend.enquiry;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.enquiry.dtos.EnquiryDetailResponse;
import com.deli.backend.enquiry.dtos.SendEnquiryReplyRequest;
import com.deli.backend.enquiry.entities.Enquiry;
import com.deli.backend.enquiry.entities.EnquiryReply;
import com.deli.backend.enquiry.entities.EnquiryStatus;
import com.deli.backend.user.UserRepository;

/**
 * Replying to an enquiry from the CRM: email the customer, keep the reply, mark it Replied.
 *
 * <p>The enquiry row is locked first, so concurrent sends of the same reply wait for each other,
 * and a {@code requestId} already saved returns without emailing again. The email goes out before
 * the reply is saved: if sending fails, nothing is saved and the status stays (503). The reverse
 * (the mail server accepted it, then the commit failed) leaves an email the CRM doesn't know about,
 * and a retry with the same requestId would send it again; rare enough to accept.
 */
@Service
public class EnquiryReplyService {

    private final EnquiryRepository enquiries;
    private final EnquiryReplyRepository replies;
    private final UserRepository users;
    private final EnquiryReplyEmails emails;
    private final EnquiryDetails details;
    private final EnquiryReplyProperties properties;
    private final Clock clock;

    public EnquiryReplyService(EnquiryRepository enquiries, EnquiryReplyRepository replies, UserRepository users,
            EnquiryReplyEmails emails, EnquiryDetails details, EnquiryReplyProperties properties, Clock clock) {
        this.enquiries = enquiries;
        this.replies = replies;
        this.users = users;
        this.emails = emails;
        this.details = details;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public EnquiryDetailResponse reply(UUID enquiryId, SendEnquiryReplyRequest request, UUID userId) {
        if (!properties.enabled()) {
            throw new ConflictException("Replying from the CRM isn't set up here. Use Reply by email.");
        }
        Enquiry enquiry = enquiries.findForUpdateById(enquiryId)
                .orElseThrow(() -> new NotFoundException("Enquiry not found"));

        if (!replies.existsByEnquiryIdAndRequestId(enquiryId, request.requestId())) {
            emails.send(enquiry, request.body());
            Instant now = clock.instant();
            replies.saveAndFlush(new EnquiryReply(enquiryId, request.requestId(), request.body(),
                    users.getReferenceById(userId), now));
            enquiry.changeStatus(EnquiryStatus.REPLIED, now);
        }
        return details.of(enquiry);
    }
}
