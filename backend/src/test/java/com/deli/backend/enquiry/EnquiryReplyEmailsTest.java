package com.deli.backend.enquiry;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.deli.backend.enquiry.EnquiryReplyEmails.ReplyEmail;
import com.deli.backend.enquiry.entities.Enquiry;

class EnquiryReplyEmailsTest {

    private static final ZoneId ADELAIDE = ZoneId.of("Australia/Adelaide");

    private static Enquiry enquiry(String message) {
        // 01:02 UTC on 26 Dec is 11:32 am in Adelaide (ACDT, +10:30)
        return new Enquiry(UUID.randomUUID(), Instant.parse("2026-12-26T01:02:03Z"), "Sam Taylor", "sam@example.com",
                null, "Hampers and gifts", message, "/contact");
    }

    @Test
    void compose_subjectNamesTheType() {
        ReplyEmail email = EnquiryReplyEmails.compose(enquiry("Hi"), "Yes!", "EGM", ADELAIDE);

        assertThat(email.subject()).isEqualTo("Re: your enquiry (Hampers and gifts)");
    }

    @Test
    void compose_replyThenSignatureThenTheirMessageQuoted_inAdelaideTime() {
        ReplyEmail email = EnquiryReplyEmails.compose(enquiry("Could you do a hamper?\n\nAround $80."),
                "Hi Sam,\nYes, Friday works.", "European Grocery Market\n08 8000 0000\n", ADELAIDE);

        assertThat(email.text()).isEqualTo("""
                Hi Sam,
                Yes, Friday works.

                --
                European Grocery Market
                08 8000 0000

                On 26 Dec 2026, 11:32 AM, Sam Taylor wrote:
                > Could you do a hamper?
                >
                > Around $80.
                """);
    }
}
