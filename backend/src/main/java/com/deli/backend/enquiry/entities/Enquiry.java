package com.deli.backend.enquiry.entities;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * An enquiry from the storefront's contact form (V17), moved here from the queue by
 * {@code EnquiryInbox}. Everything but the status is the customer's, as the storefront's function
 * accepted it, and never changes.
 */
@Entity
@Table(name = "enquiries")
public class Enquiry {

    @Id
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "message_id", nullable = false, updatable = false)
    private UUID messageId;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    @Column(nullable = false, updatable = false, length = 100)
    private String name;

    @Column(nullable = false, updatable = false, length = 254)
    private String email;

    @Column(updatable = false, length = 30)
    private String phone;

    @Column(nullable = false, updatable = false, length = 50)
    private String type;

    @Column(nullable = false, updatable = false, length = 2000)
    private String message;

    @Column(updatable = false, length = 200)
    private String page;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EnquiryStatus status = EnquiryStatus.NEW;

    @Column(name = "status_changed_at")
    private Instant statusChangedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Enquiry() {
    }

    public Enquiry(UUID messageId, Instant receivedAt, String name, String email, String phone, String type,
            String message, String page) {
        this.messageId = messageId;
        this.receivedAt = receivedAt;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.type = type;
        this.message = message;
        this.page = page;
    }

    /** Sets the status; changing it records when. Setting the same status again changes nothing. */
    public void changeStatus(EnquiryStatus status, Instant now) {
        if (this.status != status) {
            this.status = status;
            this.statusChangedAt = now;
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }

    public String getPage() {
        return page;
    }

    public EnquiryStatus getStatus() {
        return status;
    }

    public Instant getStatusChangedAt() {
        return statusChangedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
