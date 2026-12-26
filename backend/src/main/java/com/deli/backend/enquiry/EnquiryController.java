package com.deli.backend.enquiry;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.auth.AuthenticatedUser;
import com.deli.backend.common.dtos.PageResponse;
import com.deli.backend.enquiry.dtos.EnquiryDetailResponse;
import com.deli.backend.enquiry.dtos.EnquiryResponse;
import com.deli.backend.enquiry.dtos.EnquirySearchParams;
import com.deli.backend.enquiry.dtos.SendEnquiryReplyRequest;
import com.deli.backend.enquiry.dtos.UpdateEnquiryRequest;

import jakarta.validation.Valid;

/**
 * Enquiries from the storefront's contact form. Any staff role reads them, changes their status and
 * replies (the URL rule's deny-by-default already requires a staff role). A reply is emailed from
 * enquiries@; the customer's answer comes to the shop's inbox, not back here.
 */
@RestController
@RequestMapping("/enquiries")
public class EnquiryController {

    private final EnquiryService enquiryService;
    private final EnquiryReplyService replyService;

    public EnquiryController(EnquiryService enquiryService, EnquiryReplyService replyService) {
        this.enquiryService = enquiryService;
        this.replyService = replyService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<EnquiryResponse>> search(@ModelAttribute @Valid EnquirySearchParams params) {
        return ResponseEntity.ok(enquiryService.search(params));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EnquiryDetailResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(enquiryService.get(id));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<EnquiryDetailResponse> update(@PathVariable UUID id,
            @RequestBody @Valid UpdateEnquiryRequest data) {
        return ResponseEntity.ok(enquiryService.update(id, data));
    }

    @PostMapping("/{id}/replies")
    public ResponseEntity<EnquiryDetailResponse> reply(@AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID id, @RequestBody @Valid SendEnquiryReplyRequest data) {
        return ResponseEntity.status(HttpStatus.CREATED).body(replyService.reply(id, data, user.id()));
    }
}
