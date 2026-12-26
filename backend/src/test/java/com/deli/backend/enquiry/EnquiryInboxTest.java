package com.deli.backend.enquiry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;

import com.azure.core.http.rest.PagedIterable;
import com.azure.core.util.BinaryData;
import com.azure.core.util.Context;
import com.azure.storage.queue.QueueClient;
import com.azure.storage.queue.models.QueueMessageItem;
import com.azure.storage.queue.models.QueueStorageException;
import com.deli.backend.enquiry.EnquiryQueueConfiguration.EnquiryQueues;
import com.deli.backend.enquiry.entities.Enquiry;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import tools.jackson.databind.json.JsonMapper;

/** The drain's handling of each kind of message, with the queues and the repository mocked. */
class EnquiryInboxTest {

    private static final String VALID = """
            {"id":"%s","receivedAt":"2026-12-26T01:02:03.456Z","name":" Sam ","email":"sam@example.com",
             "phone":"","type":"Wholesale","message":"Do you stock Comté?","page":"/contact","extra":"ignored"}
            """;

    private static ValidatorFactory validatorFactory;

    private QueueClient inbox;
    private QueueClient poison;
    private EnquiryRepository repo;
    private final Instant now = Instant.parse("2026-12-26T02:00:00Z");

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    @BeforeEach
    void setUp() {
        inbox = mock(QueueClient.class);
        poison = mock(QueueClient.class);
        repo = mock(EnquiryRepository.class);
    }

    private EnquiryInbox inbox(int maxPerDrain, Duration minInterval) {
        return inbox(maxPerDrain, minInterval, Clock.fixed(now, ZoneOffset.UTC));
    }

    private EnquiryInbox inbox(int maxPerDrain, Duration minInterval, Clock clock) {
        var properties = new EnquiryQueueProperties("https://acct.queue.core.windows.net", null,
                "enquiries", "enquiries-poison", maxPerDrain, minInterval, 5);
        return new EnquiryInbox(new EnquiryQueues(inbox, poison), repo, JsonMapper.builder().build(),
                validatorFactory.getValidator(), properties, clock);
    }

    /** A clock the test moves forward. */
    private static final class MovableClock extends Clock {
        private Instant instant;

        MovableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public Instant instant() {
            return instant;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    private EnquiryInbox inbox() {
        return inbox(320, Duration.ZERO);
    }

    private static QueueMessageItem item(String text, long dequeueCount) {
        return new QueueMessageItem()
                .setMessageId(UUID.randomUUID().toString())
                .setPopReceipt("receipt")
                .setDequeueCount(dequeueCount)
                .setBody(BinaryData.fromString(text));
    }

    private static QueueMessageItem valid() {
        return item(VALID.formatted(UUID.randomUUID()), 1);
    }

    /** Each receive call hands out the next batch, then nothing. */
    @SafeVarargs
    @SuppressWarnings("unchecked")
    private void queue(List<QueueMessageItem>... batches) {
        List<List<QueueMessageItem>> remaining = new ArrayList<>(Arrays.asList(batches));
        when(inbox.receiveMessages(anyInt(), any(), any(), any())).thenAnswer(call -> {
            PagedIterable<QueueMessageItem> page = mock(PagedIterable.class);
            int max = call.getArgument(0);
            List<QueueMessageItem> next = remaining.isEmpty() ? List.of() : remaining.removeFirst();
            when(page.stream()).thenAnswer(ignored -> next.stream().limit(max)); // like the service
            return page;
        });
    }

    @Test
    void drain_validMessage_savesTrimmedRowThenDeletesTheMessage() {
        QueueMessageItem item = valid();
        queue(List.of(item));

        assertThat(inbox().drain()).isEqualTo(1);

        var saved = ArgumentCaptor.forClass(Enquiry.class);
        verify(repo).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("Sam");
        assertThat(saved.getValue().getPhone()).isNull(); // blank becomes null
        assertThat(saved.getValue().getType()).isEqualTo("Wholesale");
        assertThat(saved.getValue().getReceivedAt()).isEqualTo(Instant.parse("2026-12-26T01:02:03.456Z"));
        verify(inbox).deleteMessage(item.getMessageId(), "receipt");
        verify(poison, never()).sendMessageWithResponse(any(String.class), any(), any(), any(), any());
    }

    @Test
    void drain_messageAlreadySaved_deletesItWithoutSavingAgain() {
        QueueMessageItem item = valid();
        queue(List.of(item));
        when(repo.existsByMessageId(any())).thenReturn(true);

        assertThat(inbox().drain()).isZero();

        verify(repo, never()).saveAndFlush(any());
        verify(inbox).deleteMessage(item.getMessageId(), "receipt");
    }

    @Test
    void drain_concurrentDrainSavedItFirst_uniqueViolationCountsAsSaved() {
        QueueMessageItem item = valid();
        queue(List.of(item));
        when(repo.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException(
                "x", new SQLException("Violation of UNIQUE KEY constraint 'uq_enquiries_message_id'.")));

        assertThat(inbox().drain()).isZero();

        verify(inbox).deleteMessage(item.getMessageId(), "receipt");
        verify(poison, never()).sendMessageWithResponse(any(String.class), any(), any(), any(), any());
    }

    @Test
    void drain_notJson_movesItToThePoisonQueue() {
        QueueMessageItem item = item("not json", 1);
        queue(List.of(item));

        assertThat(inbox().drain()).isZero();

        verify(poison).sendMessageWithResponse(eq("not json"), eq(null), eq(EnquiryInbox.NEVER), eq(null),
                eq(Context.NONE));
        verify(inbox).deleteMessage(item.getMessageId(), "receipt");
        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void drain_invalidFields_movesItToThePoisonQueue() {
        String text = """
                {"id":"%s","receivedAt":"2026-12-26T01:02:03Z","name":"","email":"nope","type":"Wholesale","message":"Hi"}
                """.formatted(UUID.randomUUID());
        queue(List.of(item(text, 1)));

        assertThat(inbox().drain()).isZero();

        verify(poison).sendMessageWithResponse(eq(text), any(), any(), any(), any());
        verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void drain_saveFailsBeforeTheLastTry_leavesItOnTheQueue() {
        QueueMessageItem item = item(VALID.formatted(UUID.randomUUID()), 4);
        queue(List.of(item));
        when(repo.saveAndFlush(any())).thenThrow(new QueryTimeoutException("db asleep"));

        assertThat(inbox().drain()).isZero();

        verify(inbox, never()).deleteMessage(any(), any());
        verify(poison, never()).sendMessageWithResponse(any(String.class), any(), any(), any(), any());
    }

    @Test
    void drain_saveFailsOnTheLastTry_movesItToThePoisonQueue() {
        QueueMessageItem item = item(VALID.formatted(UUID.randomUUID()), 5);
        queue(List.of(item));
        when(repo.saveAndFlush(any())).thenThrow(new QueryTimeoutException("db asleep"));

        inbox().drain();

        verify(poison).sendMessageWithResponse(any(String.class), any(), any(), any(), any());
        verify(inbox).deleteMessage(item.getMessageId(), "receipt");
    }

    @Test
    void drain_queueUnreachable_returnsZeroWithoutThrowing() {
        when(inbox.receiveMessages(anyInt(), any(), any(), any()))
                .thenThrow(new QueueStorageException("down", null, null));

        assertThat(inbox().drain()).isZero();
    }

    @Test
    void drain_afterAQueueFailure_skipsForAMinute_thenTriesAgain() {
        when(inbox.receiveMessages(anyInt(), any(), any(), any()))
                .thenThrow(new QueueStorageException("down", null, null));
        MovableClock clock = new MovableClock(now);
        EnquiryInbox inbox = inbox(320, Duration.ZERO, clock);

        inbox.drain();
        clock.advance(EnquiryInbox.FAILURE_BACKOFF.minusSeconds(1));
        inbox.drain(); // still backing off: no queue call
        verify(this.inbox, times(1)).receiveMessages(anyInt(), any(), any(), any());

        clock.advance(Duration.ofSeconds(1));
        inbox.drain();
        verify(this.inbox, times(2)).receiveMessages(anyInt(), any(), any(), any());
    }

    @Test
    void drain_severalBatches_readsUntilTheQueueIsEmpty() {
        queue(List.of(valid(), valid()), List.of(valid()));

        assertThat(inbox().drain()).isEqualTo(3);

        verify(inbox, times(3)).receiveMessages(anyInt(), any(), any(), any());
    }

    @Test
    void drain_stopsAtMaxPerDrain() {
        List<QueueMessageItem> batch = IntStream.range(0, 2).mapToObj(i -> valid()).toList();
        queue(batch, batch, batch);

        assertThat(inbox(3, Duration.ZERO).drain()).isEqualTo(3);

        // asks for 3, gets 2, asks for the 1 left, then stops without a third call
        verify(inbox).receiveMessages(eq(1), any(), any(), any());
        verify(inbox, times(2)).receiveMessages(anyInt(), any(), any(), any());
    }

    @Test
    void drain_enquiriesOff_doesNothing() {
        var properties = new EnquiryQueueProperties(null, null, "enquiries", "enquiries-poison", 320, Duration.ZERO, 5);
        EnquiryInbox off = new EnquiryInbox(EnquiryQueueConfiguration.EnquiryQueues.OFF, repo,
                JsonMapper.builder().build(), validatorFactory.getValidator(), properties, Clock.systemUTC());

        assertThat(off.drain()).isZero();
    }

    @Test
    void drain_withinMinInterval_isSkipped() {
        queue();
        EnquiryInbox inbox = inbox(320, Duration.ofSeconds(5));

        inbox.drain();
        inbox.drain();

        verify(this.inbox, times(1)).receiveMessages(anyInt(), any(), any(), any());
    }
}
