package com.deli.backend.enquiry;

import java.time.Clock;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.deli.backend.common.dtos.PageResponse;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.enquiry.dtos.EnquiryDetailResponse;
import com.deli.backend.enquiry.dtos.EnquiryResponse;
import com.deli.backend.enquiry.dtos.EnquirySearchParams;
import com.deli.backend.enquiry.dtos.UpdateEnquiryRequest;
import com.deli.backend.enquiry.entities.Enquiry;

@Service
public class EnquiryService {

    /** Newest first; the id keeps pages stable when two arrive in the same instant. */
    static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("receivedAt"), Sort.Order.desc("id"));

    private final EnquiryRepository repo;
    private final EnquiryInbox inbox;
    private final EnquiryDetails details;
    private final Clock clock;

    public EnquiryService(EnquiryRepository repo, EnquiryInbox inbox, EnquiryDetails details, Clock clock) {
        this.repo = repo;
        this.inbox = inbox;
        this.details = details;
        this.clock = clock;
    }

    /**
     * Moves waiting enquiries in from the queue first. Deliberately not {@code @Transactional}: the
     * drain saves each message in its own transaction, and the page is read after it.
     */
    public PageResponse<EnquiryResponse> search(EnquirySearchParams params) {
        inbox.drain();
        PageRequest pageable = PageRequest.of(params.pageOrDefault() - 1, params.sizeOrDefault(), NEWEST_FIRST);
        return PageResponse.from(repo.search(params.statusOrNull(), params.type(), pageable), EnquiryResponse::from);
    }

    @Transactional(readOnly = true)
    public EnquiryDetailResponse get(UUID id) {
        return details.of(find(id));
    }

    @Transactional
    public EnquiryDetailResponse update(UUID id, UpdateEnquiryRequest data) {
        Enquiry enquiry = find(id);
        enquiry.changeStatus(data.statusValue(), clock.instant());
        return details.of(repo.saveAndFlush(enquiry));
    }

    private Enquiry find(UUID id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Enquiry not found"));
    }
}
