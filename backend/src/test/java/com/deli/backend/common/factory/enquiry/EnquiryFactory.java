package com.deli.backend.common.factory.enquiry;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.common.factory.BaseFactory;
import com.deli.backend.enquiry.EnquiryMessage;
import com.deli.backend.enquiry.EnquiryQueueConfiguration.EnquiryQueues;
import com.deli.backend.enquiry.EnquiryReplyRepository;
import com.deli.backend.enquiry.EnquiryRepository;
import com.deli.backend.enquiry.entities.Enquiry;
import com.deli.backend.enquiry.entities.EnquiryReply;
import com.deli.backend.enquiry.entities.EnquiryStatus;
import com.deli.backend.user.entities.User;
import com.github.javafaker.Faker;

import tools.jackson.databind.ObjectMapper;

/**
 * Enquiries as saved rows ({@link #create}), and as messages on the test queues in Azurite, the way
 * the storefront's function sends them ({@link #enqueue}). The queues aren't emptied by
 * {@code cleanup.sql}: tests that use them call {@link #clearQueues()} first.
 */
@Component
@Profile("test")
public class EnquiryFactory extends BaseFactory {

    private final EnquiryRepository repo;
    private final EnquiryReplyRepository replies;
    private final EnquiryQueues queues;
    private final ObjectMapper objectMapper;

    public EnquiryFactory(Faker faker, EnquiryRepository repo, EnquiryReplyRepository replies, EnquiryQueues queues,
            ObjectMapper objectMapper) {
        super(faker);
        this.repo = repo;
        this.replies = replies;
        this.queues = queues;
        this.objectMapper = objectMapper;
    }

    /** A reply already sent (saved directly; no email). */
    public EnquiryReply createReply(Enquiry enquiry, User sentBy, String body, Instant sentAt) {
        return replies.saveAndFlush(new EnquiryReply(enquiry.getId(), UUID.randomUUID(), body, sentBy, sentAt));
    }

    public long replyCount(Enquiry enquiry) {
        return replies.findByEnquiryIdOrderBySentAtAscIdAsc(enquiry.getId()).size();
    }

    public Enquiry build(EnquiryFactoryOptions options) {
        int n = incrementAndGet();
        Enquiry enquiry = new Enquiry(UUID.randomUUID(),
                options.getReceivedAt() != null ? options.getReceivedAt() : Instant.now(),
                options.getName() != null ? options.getName() : faker().name().fullName() + " " + n,
                "customer" + n + "@example.com", null,
                options.getType() != null ? options.getType() : "General question",
                faker().lorem().sentence(), null);
        if (options.getStatus() != null) {
            enquiry.changeStatus(options.getStatus(), Instant.now());
        }
        return enquiry;
    }

    public Enquiry build() {
        return build(EnquiryFactoryOptions.builder().build());
    }

    public Enquiry create(EnquiryFactoryOptions options) {
        return repo.saveAndFlush(build(options));
    }

    public Enquiry create() {
        return create(EnquiryFactoryOptions.builder().build());
    }

    /** A valid queue message with generated details. */
    public EnquiryMessage message() {
        int n = incrementAndGet();
        return new EnquiryMessage(UUID.randomUUID(), Instant.parse("2026-12-26T01:02:03.456Z"),
                "Customer " + n, "customer" + n + "@example.com", "0400 000 000", "Hampers and gifts",
                "A hamper for Friday, please. (" + n + ")", "/contact");
    }

    /** Puts the message on the test queue as JSON text, like the storefront's function. */
    public void enqueue(EnquiryMessage message) {
        enqueueRaw(objectMapper.writeValueAsString(message));
    }

    /** Puts these fields on the queue as JSON (to send what the record can't: extra or missing fields). */
    public void enqueue(Map<String, Object> fields) {
        enqueueRaw(objectMapper.writeValueAsString(fields));
    }

    public void enqueueRaw(String text) {
        queues.inbox().sendMessage(text);
    }

    /** Messages visible on the queue (at most 32, plenty for a test). */
    public long queued() {
        return queues.inbox().peekMessages(32, null, null).stream().count();
    }

    public long poisoned() {
        return queues.poison().peekMessages(32, null, null).stream().count();
    }

    public void clearQueues() {
        queues.inbox().clearMessages();
        queues.poison().clearMessages();
    }

    public Enquiry find(UUID id) {
        return repo.findById(id).orElseThrow();
    }

    public long count() {
        return repo.count();
    }

    public long countByStatus(EnquiryStatus status) {
        return repo.countByStatus(status);
    }

    @Override
    public boolean repoEmpty() {
        return repo.count() == 0;
    }
}
