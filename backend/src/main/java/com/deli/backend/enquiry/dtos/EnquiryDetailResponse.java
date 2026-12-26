package com.deli.backend.enquiry.dtos;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.deli.backend.enquiry.entities.Enquiry;

/**
 * One enquiry with its replies ({@code GET}/{@code PATCH /enquiries/{id}}, {@code POST …/replies}).
 * The list uses {@link EnquiryResponse}, without replies. {@code canReply} is false where the API
 * can't send email (staging): the CRM then offers only "Reply by email".
 */
public record EnquiryDetailResponse(UUID id, Instant receivedAt, String name, String email, String phone,
        String type, String message, String page, String status, Instant statusChangedAt,
        List<EnquiryReplyResponse> replies, boolean canReply) {

    public static EnquiryDetailResponse from(Enquiry enquiry, List<EnquiryReplyResponse> replies, boolean canReply) {
        return new EnquiryDetailResponse(enquiry.getId(), enquiry.getReceivedAt(), enquiry.getName(),
                enquiry.getEmail(), enquiry.getPhone(), enquiry.getType(), enquiry.getMessage(), enquiry.getPage(),
                enquiry.getStatus().name(), enquiry.getStatusChangedAt(), replies, canReply);
    }
}
