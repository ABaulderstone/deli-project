package com.deli.backend.enquiry;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.deli.backend.enquiry.dtos.EnquiryDetailResponse;
import com.deli.backend.enquiry.dtos.EnquiryReplyResponse;
import com.deli.backend.enquiry.entities.Enquiry;

/** Builds {@link EnquiryDetailResponse}: the enquiry, its replies, and whether replying is on. */
@Component
public class EnquiryDetails {

    private final EnquiryReplyRepository replies;
    private final EnquiryReplyProperties properties;

    public EnquiryDetails(EnquiryReplyRepository replies, EnquiryReplyProperties properties) {
        this.replies = replies;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public EnquiryDetailResponse of(Enquiry enquiry) {
        var list = replies.findByEnquiryIdOrderBySentAtAscIdAsc(enquiry.getId()).stream()
                .map(EnquiryReplyResponse::from).toList();
        return EnquiryDetailResponse.from(enquiry, list, properties.enabled());
    }
}
