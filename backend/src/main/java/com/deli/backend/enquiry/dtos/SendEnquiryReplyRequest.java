package com.deli.backend.enquiry.dtos;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * {@code POST /enquiries/{id}/replies}. {@code requestId} is made by the CRM once per reply and
 * reused on a retry, so a double click or a lost response can't email the customer twice. The body
 * keeps its line breaks (only the ends are trimmed, and Windows line endings become {@code \n}).
 */
public record SendEnquiryReplyRequest(
        @NotBlank @Size(max = MAX_BODY) String body,
        @NotNull UUID requestId) {

    public static final int MAX_BODY = 4000;

    public SendEnquiryReplyRequest {
        body = body == null ? null : body.replace("\r\n", "\n").strip();
    }
}
