package com.deli.backend.enquiry;

import java.time.Instant;
import java.util.UUID;

import com.deli.backend.enquiry.entities.Enquiry;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * One message on the {@code enquiries} queue, as the storefront's function writes it
 * ({@code storefront/api/src/enquiry.ts}): plain JSON text. The contract is "Enquiry queue" in the
 * root CLAUDE.md. The function has already checked it; it's checked again here because the queue
 * is a boundary, and a message that fails goes to the poison queue rather than the table. Unknown
 * fields are ignored, so the function can add some first.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EnquiryMessage(
        @NotNull UUID id,
        @NotNull Instant receivedAt,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email @Size(max = 254) String email,
        @Size(max = 30) String phone,
        @NotBlank @Size(max = 50) String type,
        @NotBlank @Size(max = 2000) String message,
        @Size(max = 200) String page) {

    public Enquiry toEntity() {
        return new Enquiry(id, receivedAt, name.strip(), email.strip(), blankToNull(phone), type.strip(),
                message.strip(), blankToNull(page));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
