package com.deli.backend.enquiry;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.deli.backend.enquiry.entities.EnquiryReply;

public interface EnquiryReplyRepository extends JpaRepository<EnquiryReply, UUID> {

    /** Oldest first, with who sent each (for their names). */
    @EntityGraph(attributePaths = "sentBy")
    List<EnquiryReply> findByEnquiryIdOrderBySentAtAscIdAsc(UUID enquiryId);

    boolean existsByEnquiryIdAndRequestId(UUID enquiryId, UUID requestId);
}
