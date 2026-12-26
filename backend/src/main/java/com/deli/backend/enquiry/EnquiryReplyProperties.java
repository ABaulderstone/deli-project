package com.deli.backend.enquiry;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Replying to enquiries from the CRM ({@code app.enquiries.replies.*}), validated at startup.
 *
 * <ul>
 * <li>{@code enabled}: off where the API can't send email (staging, which has no ACS domain); the
 * CRM then offers only "Reply by email". Prod takes it from infra ({@code ENQUIRY_REPLIES_ENABLED}).</li>
 * <li>{@code from} / {@code fromName}: the sender. In Azure it must be a sender username on the ACS
 * domain ({@code enquiries}, from {@code main.bicep}), so the customer's answer lands in the shop's
 * {@code enquiries@} inbox.</li>
 * <li>{@code signature}: added under each reply (may span lines).</li>
 * <li>{@code timeZone}: for the quoted "On …, … wrote:" line; the shop is in Adelaide.</li>
 * </ul>
 */
@Validated
@ConfigurationProperties("app.enquiries.replies")
public record EnquiryReplyProperties(
        @DefaultValue("true") boolean enabled,
        String from,
        @DefaultValue("European Grocery Market") @NotBlank String fromName,
        @DefaultValue("European Grocery Market") @NotBlank String signature,
        @DefaultValue("Australia/Adelaide") @NotNull ZoneId timeZone) {

    @AssertTrue(message = "set app.enquiries.replies.from (ENQUIRY_REPLY_FROM) while replies are enabled")
    public boolean isFromSet() {
        return !enabled || StringUtils.hasText(from);
    }
}
