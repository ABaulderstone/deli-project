package com.deli.backend.enquiry;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.deli.backend.enquiry.entities.Enquiry;
import com.deli.backend.enquiry.entities.EnquiryStatus;

public interface EnquiryRepository extends JpaRepository<Enquiry, UUID> {

    boolean existsByMessageId(UUID messageId);

    long countByStatus(EnquiryStatus status);

    /** A {@code null} filter doesn't restrict. The sort comes from the {@link Pageable}. */
    @Query("""
            SELECT e FROM Enquiry e
            WHERE (:status IS NULL OR e.status = :status)
              AND (:type IS NULL OR e.type = :type)
            """)
    Page<Enquiry> search(@Param("status") EnquiryStatus status, @Param("type") String type, Pageable pageable);
}
