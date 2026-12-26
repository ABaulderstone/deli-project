package com.deli.backend.enquiry;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.deli.backend.common.dtos.PageResponse;
import com.deli.backend.enquiry.dtos.EnquiryResponse;
import com.deli.backend.enquiry.dtos.EnquirySearchParams;
import com.deli.backend.enquiry.dtos.UpdateEnquiryRequest;

import jakarta.validation.Valid;

/**
 * Enquiries from the storefront's contact form. Any staff role reads them and changes their status
 * (the URL rule's deny-by-default already requires a staff role); answering happens by email.
 */
@RestController
@RequestMapping("/enquiries")
public class EnquiryController {

    private final EnquiryService enquiryService;

    public EnquiryController(EnquiryService enquiryService) {
        this.enquiryService = enquiryService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<EnquiryResponse>> search(@ModelAttribute @Valid EnquirySearchParams params) {
        return ResponseEntity.ok(enquiryService.search(params));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EnquiryResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(enquiryService.get(id));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<EnquiryResponse> update(@PathVariable UUID id, @RequestBody @Valid UpdateEnquiryRequest data) {
        return ResponseEntity.ok(enquiryService.update(id, data));
    }
}
