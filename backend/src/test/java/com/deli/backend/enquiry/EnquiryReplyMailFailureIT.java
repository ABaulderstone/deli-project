package com.deli.backend.enquiry;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.enquiry.entities.Enquiry;
import com.deli.backend.enquiry.entities.EnquiryStatus;

import jakarta.mail.internet.MimeMessage;

/**
 * The mail server refusing a reply: 503, nothing kept, still New. Its own class because
 * {@code @MockitoBean} gives it its own Spring context.
 */
class EnquiryReplyMailFailureIT extends IntegrationTestSuite {

    @MockitoBean
    private JavaMailSender mailSender;

    @Autowired
    public EnquiryReplyMailFailureIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @Test
    void mailServerRefuses_returns503_savesNothing_andKeepsTheStatus() {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((jakarta.mail.Session) null));
        doThrow(new MailSendException("refused")).when(mailSender).send(any(MimeMessage.class));
        Enquiry enquiry = getTestFixture().getEnquiryFactory().create();

        spec().withJwt(getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.EDITOR).build()))
                .withCsrf()
                .build()
                .body(Map.of("body", "Hi", "requestId", UUID.randomUUID().toString()))
                .when().post("/enquiries/{id}/replies", enquiry.getId())
                .then()
                .statusCode(503)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/service-unavailable"));

        assertThat(getTestFixture().getEnquiryFactory().replyCount(enquiry)).isZero();
        assertThat(getTestFixture().getEnquiryFactory().find(enquiry.getId()).getStatus()).isEqualTo(EnquiryStatus.NEW);
    }
}
