package com.deli.backend.enquiry.dtos;

import com.deli.backend.common.validation.EnumName;
import com.deli.backend.enquiry.entities.EnquiryStatus;

import jakarta.validation.constraints.NotNull;

/** {@code PATCH /enquiries/{id}}: staff only change the status; the rest is the customer's. */
public record UpdateEnquiryRequest(@NotNull @EnumName(EnquiryStatus.class) String status) {

    public EnquiryStatus statusValue() {
        return EnquiryStatus.valueOf(status);
    }
}
