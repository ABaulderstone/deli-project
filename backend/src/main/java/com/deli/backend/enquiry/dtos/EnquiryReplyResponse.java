package com.deli.backend.enquiry.dtos;

import java.time.Instant;
import java.util.UUID;

import com.deli.backend.enquiry.entities.EnquiryReply;

/** A reply sent from the CRM: what, by whom and when. */
public record EnquiryReplyResponse(UUID id, String body, SentBy sentBy, Instant sentAt) {

    public record SentBy(UUID id, String name) {
    }

    public static EnquiryReplyResponse from(EnquiryReply reply) {
        return new EnquiryReplyResponse(reply.getId(), reply.getBody(),
                new SentBy(reply.getSentBy().getId(), reply.getSentBy().getName()), reply.getSentAt());
    }
}
