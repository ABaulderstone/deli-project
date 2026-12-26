package com.deli.backend.enquiry.entities;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;

import com.deli.backend.user.entities.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A reply staff sent from the CRM (V18). It never changes once sent. */
@Entity
@Table(name = "enquiry_replies")
public class EnquiryReply {

    @Id
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "enquiry_id", nullable = false, updatable = false)
    private UUID enquiryId;

    @Column(name = "request_id", nullable = false, updatable = false)
    private UUID requestId;

    @Column(nullable = false, updatable = false, length = 4000)
    private String body;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sent_by", nullable = false, updatable = false)
    private User sentBy;

    @Column(name = "sent_at", nullable = false, updatable = false)
    private Instant sentAt;

    protected EnquiryReply() {
    }

    public EnquiryReply(UUID enquiryId, UUID requestId, String body, User sentBy, Instant sentAt) {
        this.enquiryId = enquiryId;
        this.requestId = requestId;
        this.body = body;
        this.sentBy = sentBy;
        this.sentAt = sentAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getEnquiryId() {
        return enquiryId;
    }

    public UUID getRequestId() {
        return requestId;
    }

    public String getBody() {
        return body;
    }

    public User getSentBy() {
        return sentBy;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}
