package com.deli.backend.enquiry.dtos;

import java.time.Instant;
import java.util.UUID;

import com.deli.backend.enquiry.entities.Enquiry;

/** An enquiry, for staff. {@code phone} and {@code page} may be {@code null}. */
public record EnquiryResponse(UUID id, Instant receivedAt, String name, String email, String phone, String type,
        String message, String page, String status, Instant statusChangedAt) {

    public static EnquiryResponse from(Enquiry enquiry) {
        return new EnquiryResponse(enquiry.getId(), enquiry.getReceivedAt(), enquiry.getName(), enquiry.getEmail(),
                enquiry.getPhone(), enquiry.getType(), enquiry.getMessage(), enquiry.getPage(),
                enquiry.getStatus().name(), enquiry.getStatusChangedAt());
    }
}
