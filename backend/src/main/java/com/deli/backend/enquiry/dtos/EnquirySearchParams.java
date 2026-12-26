package com.deli.backend.enquiry.dtos;

import com.deli.backend.common.utils.TextNormalizer;
import com.deli.backend.common.validation.EnumName;
import com.deli.backend.enquiry.entities.EnquiryStatus;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Query parameters of {@code GET /enquiries}, bound with {@code @ModelAttribute}. A missing (or
 * blank) filter doesn't restrict the list.
 *
 * @param status {@code NEW}, {@code REPLIED} or {@code CLOSED}
 * @param type   one of the form's types, matched exactly
 * @param page   one-based, default 1
 * @param size   1 to {@value #MAX_SIZE}, default {@value #DEFAULT_SIZE}
 */
public record EnquirySearchParams(
        @EnumName(EnquiryStatus.class) String status,
        @Size(max = 50) String type,
        @Min(1) Integer page,
        @Min(1) @Max(MAX_SIZE) Integer size) {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    public EnquirySearchParams {
        status = blankToNull(TextNormalizer.clean(status));
        type = blankToNull(TextNormalizer.clean(type));
    }

    private static String blankToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    public EnquiryStatus statusOrNull() {
        return status == null ? null : EnquiryStatus.valueOf(status);
    }

    public int pageOrDefault() {
        return page == null ? 1 : page;
    }

    public int sizeOrDefault() {
        return size == null ? DEFAULT_SIZE : size;
    }
}
