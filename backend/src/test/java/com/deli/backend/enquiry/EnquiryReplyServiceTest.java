package com.deli.backend.enquiry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.common.exceptions.ServiceUnavailableException;
import com.deli.backend.enquiry.dtos.SendEnquiryReplyRequest;
import com.deli.backend.enquiry.entities.Enquiry;
import com.deli.backend.enquiry.entities.EnquiryReply;
import com.deli.backend.enquiry.entities.EnquiryStatus;
import com.deli.backend.user.UserRepository;
import com.deli.backend.user.entities.User;

@ExtendWith(MockitoExtension.class)
class EnquiryReplyServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T03:00:00Z");
    private static final UUID ENQUIRY_ID = UUID.randomUUID();
    private static final UUID USER_ID = UUID.randomUUID();

    @Mock
    private EnquiryRepository enquiries;
    @Mock
    private EnquiryReplyRepository replies;
    @Mock
    private UserRepository users;
    @Mock
    private EnquiryReplyEmails emails;
    @Mock
    private EnquiryDetails details;

    private EnquiryReplyService service(boolean enabled) {
        var properties = new EnquiryReplyProperties(enabled, "enquiries@deli.test", "European Grocery Market",
                "European Grocery Market", ZoneId.of("Australia/Adelaide"));
        return new EnquiryReplyService(enquiries, replies, users, emails, details, properties,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static Enquiry enquiry() {
        return new Enquiry(UUID.randomUUID(), Instant.parse("2026-12-25T00:00:00Z"), "Sam", "sam@example.com", null,
                "Wholesale", "Hello", null);
    }

    private static SendEnquiryReplyRequest request() {
        return new SendEnquiryReplyRequest("  Thanks Sam!\r\nSee you Friday.  ", UUID.randomUUID());
    }

    @Test
    void reply_locksThenEmailsThenSavesAndMarksReplied() {
        Enquiry enquiry = enquiry();
        SendEnquiryReplyRequest request = request();
        User staff = new User();
        when(enquiries.findForUpdateById(ENQUIRY_ID)).thenReturn(Optional.of(enquiry));
        when(users.getReferenceById(USER_ID)).thenReturn(staff);

        service(true).reply(ENQUIRY_ID, request, USER_ID);

        var order = inOrder(enquiries, emails, replies);
        order.verify(enquiries).findForUpdateById(ENQUIRY_ID);
        order.verify(emails).send(enquiry, "Thanks Sam!\nSee you Friday.");
        var saved = ArgumentCaptor.forClass(EnquiryReply.class);
        order.verify(replies).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getRequestId()).isEqualTo(request.requestId());
        assertThat(saved.getValue().getBody()).isEqualTo("Thanks Sam!\nSee you Friday.");
        assertThat(saved.getValue().getSentBy()).isSameAs(staff);
        assertThat(saved.getValue().getSentAt()).isEqualTo(NOW);
        assertThat(enquiry.getStatus()).isEqualTo(EnquiryStatus.REPLIED);
        assertThat(enquiry.getStatusChangedAt()).isEqualTo(NOW);
        verify(details).of(enquiry);
    }

    @Test
    void reply_sameRequestIdAgain_doesNotEmailTwice() {
        Enquiry enquiry = enquiry();
        SendEnquiryReplyRequest request = request();
        when(enquiries.findForUpdateById(ENQUIRY_ID)).thenReturn(Optional.of(enquiry));
        when(replies.existsByEnquiryIdAndRequestId(ENQUIRY_ID, request.requestId())).thenReturn(true);

        service(true).reply(ENQUIRY_ID, request, USER_ID);

        verifyNoInteractions(emails);
        verify(replies, never()).saveAndFlush(any());
        verify(details).of(enquiry);
    }

    @Test
    void reply_emailFails_savesNothingAndKeepsTheStatus() {
        Enquiry enquiry = enquiry();
        when(enquiries.findForUpdateById(ENQUIRY_ID)).thenReturn(Optional.of(enquiry));
        doThrow(new ServiceUnavailableException("down")).when(emails).send(any(), any());

        assertThatThrownBy(() -> service(true).reply(ENQUIRY_ID, request(), USER_ID))
                .isInstanceOf(ServiceUnavailableException.class);

        verify(replies, never()).saveAndFlush(any());
        assertThat(enquiry.getStatus()).isEqualTo(EnquiryStatus.NEW);
    }

    @Test
    void reply_disabled_throwsConflictWithoutTouchingAnything() {
        assertThatThrownBy(() -> service(false).reply(ENQUIRY_ID, request(), USER_ID))
                .isInstanceOf(ConflictException.class);

        verifyNoInteractions(enquiries, emails, replies);
    }

    @Test
    void reply_unknownEnquiry_throwsNotFound() {
        when(enquiries.findForUpdateById(ENQUIRY_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service(true).reply(ENQUIRY_ID, request(), USER_ID))
                .isInstanceOf(NotFoundException.class);
        verifyNoInteractions(emails);
    }
}
