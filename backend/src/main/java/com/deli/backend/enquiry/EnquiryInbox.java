package com.deli.backend.enquiry;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import com.azure.core.util.Context;
import com.azure.storage.queue.models.QueueMessageItem;
import com.deli.backend.common.utils.ConstraintViolations;
import com.deli.backend.enquiry.EnquiryQueueConfiguration.EnquiryQueues;

import jakarta.validation.Validator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Moves enquiries from the queue into the {@code enquiries} table. There's no timer and no queue
 * trigger: the API is asleep most of the time, so {@link #drain()} runs when staff look (the
 * Enquiries list and the dashboard), and an enquiry never wakes the API or the database. The shop
 * already has the email.
 *
 * <p>Each message is deleted only after its row is saved, so a crash part-way leaves it on the queue
 * to be read again (it reappears after the visibility timeout). Delivery is therefore at-least-once,
 * and {@code uq_enquiries_message_id} makes a second save of the same message a no-op.
 *
 * <p>A message that isn't a valid enquiry goes straight to the poison queue; one that fails to save
 * goes there after {@code maxDequeueCount} tries. Nothing here throws: if the queue can't be reached,
 * staff still see what's already saved, and drains are skipped for {@link #FAILURE_BACKOFF} so only
 * one request a minute waits on a queue that's down (the clients' retries are short:
 * {@code EnquiryQueueConfiguration.retryOptions}).
 */
@Component
public class EnquiryInbox {

    private static final Logger log = LoggerFactory.getLogger(EnquiryInbox.class);

    /** The most the service hands out per receive call. */
    static final int BATCH_SIZE = 32;
    /** How long a received message stays hidden from another drain while it's handled. */
    static final Duration VISIBILITY_TIMEOUT = Duration.ofSeconds(60);
    static final Duration RECEIVE_TIMEOUT = Duration.ofSeconds(10);
    /** A message on the poison queue never expires either. */
    static final Duration NEVER = Duration.ofSeconds(-1);
    /** After a drain fails (the queue can't be reached), how long the next ones are skipped. */
    static final Duration FAILURE_BACKOFF = Duration.ofMinutes(1);

    private final EnquiryQueues queues;
    private final EnquiryRepository repo;
    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final EnquiryQueueProperties properties;
    private final Clock clock;

    private final ReentrantLock lock = new ReentrantLock();
    private volatile Instant lastDrain = Instant.MIN;
    private volatile Instant retryAfter = Instant.MIN;

    public EnquiryInbox(EnquiryQueues queues, EnquiryRepository repo, ObjectMapper objectMapper, Validator validator,
            EnquiryQueueProperties properties, Clock clock) {
        this.queues = queues;
        this.repo = repo;
        this.objectMapper = objectMapper;
        this.validator = validator;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Saves what's waiting on the queue, up to {@code maxPerDrain} messages. Skipped while another
     * request is draining, within {@code minInterval} of the last drain, or within
     * {@link #FAILURE_BACKOFF} of a failed one.
     *
     * @return how many new enquiries were saved
     */
    public int drain() {
        if (!queues.enabled() || !lock.tryLock()) {
            return 0;
        }
        Instant now = clock.instant();
        try {
            if (lastDrain.plus(properties.minInterval()).isAfter(now) || now.isBefore(retryAfter)) {
                return 0;
            }
            lastDrain = now;
            return drainLocked();
        } catch (RuntimeException e) {
            retryAfter = now.plus(FAILURE_BACKOFF);
            log.warn("Couldn't read the enquiry queue ({}); showing the enquiries already saved, and trying again "
                    + "in {} s", NestedExceptionUtils.getMostSpecificCause(e), FAILURE_BACKOFF.toSeconds());
            log.debug("Enquiry queue failure", e);
            return 0;
        } finally {
            lock.unlock();
        }
    }

    private int drainLocked() {
        int seen = 0;
        int saved = 0;
        while (seen < properties.maxPerDrain()) {
            int want = Math.min(BATCH_SIZE, properties.maxPerDrain() - seen);
            List<QueueMessageItem> batch = queues.inbox()
                    .receiveMessages(want, VISIBILITY_TIMEOUT, RECEIVE_TIMEOUT, Context.NONE)
                    .stream().toList();
            if (batch.isEmpty()) {
                break;
            }
            for (QueueMessageItem item : batch) {
                seen++;
                if (handle(item)) {
                    saved++;
                }
            }
        }
        if (saved > 0) {
            log.info("Saved {} new enquiries from the queue", saved);
        }
        return saved;
    }

    /** @return true if it saved a new row */
    private boolean handle(QueueMessageItem item) {
        String text = item.getBody() == null ? "" : item.getBody().toString();
        EnquiryMessage message;
        try {
            message = objectMapper.readValue(text, EnquiryMessage.class);
        } catch (JacksonException e) {
            // the exception's message can quote the customer's text, so log only its kind
            poison(item, text, "not a valid enquiry message (" + e.getClass().getSimpleName() + ")");
            return false;
        }
        var violations = validator.validate(message);
        if (!violations.isEmpty()) {
            poison(item, text, "invalid fields: " + violations.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage()).sorted().toList());
            return false;
        }

        boolean saved;
        try {
            saved = save(message);
        } catch (RuntimeException e) {
            if (item.getDequeueCount() >= properties.maxDequeueCount()) {
                poison(item, text, "couldn't be saved after " + item.getDequeueCount() + " tries: " + e.getMessage());
            } else {
                // left on the queue: it reappears after the visibility timeout and the next drain retries
                log.warn("Enquiry message {} couldn't be saved (try {}); it stays on the queue",
                        item.getMessageId(), item.getDequeueCount(), e);
            }
            return false;
        }
        queues.inbox().deleteMessage(item.getMessageId(), item.getPopReceipt());
        return saved;
    }

    private boolean save(EnquiryMessage message) {
        if (repo.existsByMessageId(message.id())) {
            return false;
        }
        try {
            repo.saveAndFlush(message.toEntity());
            return true;
        } catch (DataIntegrityViolationException e) {
            // another drain saved it between the check and the insert
            if (ConstraintViolations.isViolationOf(e, "uq_enquiries_message_id")) {
                return false;
            }
            throw e;
        }
    }

    private void poison(QueueMessageItem item, String text, String reason) {
        // the reason, never the text: it's a customer's personal details
        log.warn("Enquiry message {} moved to the poison queue: {}", item.getMessageId(), reason);
        queues.poison().sendMessageWithResponse(text, null, NEVER, null, Context.NONE);
        queues.inbox().deleteMessage(item.getMessageId(), item.getPopReceipt());
    }
}
