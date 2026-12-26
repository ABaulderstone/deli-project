package com.deli.backend.enquiry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.enquiry.dtos.EnquirySearchParams;
import com.deli.backend.enquiry.dtos.UpdateEnquiryRequest;
import com.deli.backend.enquiry.entities.Enquiry;
import com.deli.backend.enquiry.entities.EnquiryStatus;

@ExtendWith(MockitoExtension.class)
class EnquiryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T03:00:00Z");

    @Mock
    private EnquiryRepository repo;

    @Mock
    private EnquiryInbox inbox;

    @Mock
    private EnquiryReplyRepository replies;

    private EnquiryService service;

    @BeforeEach
    void setUp() {
        var details = new EnquiryDetails(replies, new EnquiryReplyProperties(true, "enquiries@deli.test",
                "European Grocery Market", "European Grocery Market", ZoneId.of("Australia/Adelaide")));
        service = new EnquiryService(repo, inbox, details, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static Enquiry enquiry() {
        return new Enquiry(UUID.randomUUID(), Instant.parse("2026-12-25T00:00:00Z"), "Sam", "sam@example.com", null,
                "Wholesale", "Hello", null);
    }

    @Test
    void search_drainsTheQueueBeforeReading_newestFirstOneBasedPage() {
        when(repo.search(eq(EnquiryStatus.NEW), isNull(), any(Pageable.class)))
                .thenAnswer(call -> new PageImpl<>(List.of(enquiry()), call.getArgument(2), 1));

        var page = service.search(new EnquirySearchParams("NEW", " ", 2, 10));

        var order = inOrder(inbox, repo);
        order.verify(inbox).drain();
        order.verify(repo).search(EnquiryStatus.NEW, null, PageRequest.of(1, 10, EnquiryService.NEWEST_FIRST));
        assertThat(page.page()).isEqualTo(2);
    }

    @Test
    void update_newStatus_recordsWhenItChanged() {
        Enquiry enquiry = enquiry();
        UUID id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(Optional.of(enquiry));
        when(repo.saveAndFlush(enquiry)).thenReturn(enquiry);

        var response = service.update(id, new UpdateEnquiryRequest("REPLIED"));

        assertThat(response.status()).isEqualTo("REPLIED");
        assertThat(response.statusChangedAt()).isEqualTo(NOW);
    }

    @Test
    void update_sameStatus_keepsWhenItLastChanged() {
        Enquiry enquiry = enquiry();
        UUID id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(Optional.of(enquiry));
        when(repo.saveAndFlush(enquiry)).thenReturn(enquiry);

        var response = service.update(id, new UpdateEnquiryRequest("NEW"));

        assertThat(response.statusChangedAt()).isNull();
    }

    @Test
    void update_unknownId_throwsNotFound() {
        UUID id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(id, new UpdateEnquiryRequest("CLOSED")))
                .isInstanceOf(NotFoundException.class);
        verify(repo, never()).saveAndFlush(any());
    }
}
