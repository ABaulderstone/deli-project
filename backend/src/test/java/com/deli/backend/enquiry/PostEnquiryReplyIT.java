package com.deli.backend.enquiry;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.Mailpit;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.enquiry.EnquiryFactory;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.enquiry.entities.Enquiry;
import com.deli.backend.enquiry.entities.EnquiryStatus;
import com.deli.backend.user.entities.User;

/** Replying from the CRM: the email goes out (Mailpit), the reply is kept and the enquiry is Replied. */
class PostEnquiryReplyIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/enquiries/{id}/replies";

    @Autowired
    public PostEnquiryReplyIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private EnquiryFactory enquiries() {
        return getTestFixture().getEnquiryFactory();
    }

    private User user(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).name("Jo").build());
    }

    private static Map<String, Object> reply(String body) {
        return Map.of("body", body, "requestId", UUID.randomUUID().toString());
    }

    @BeforeEach
    void emptyMailpit() {
        Mailpit.clear();
    }

    @Nested
    class WithEditorJwt {

        @Test
        void validReply_emailsTheCustomer_keepsIt_andMarksReplied() {
            Enquiry enquiry = enquiries().create();

            spec().withJwt(user(Role.EDITOR)).withCsrf()
                    .build()
                    .body(Map.of("body", "  Hi!\r\nFriday works.  ", "requestId", UUID.randomUUID().toString()))
                    .when().post(ENDPOINT, enquiry.getId())
                    .then()
                    .statusCode(201)
                    .body(matchesJsonSchemaInClasspath("schemas/enquiry-detail.json"))
                    .body("status", equalTo("REPLIED"))
                    .body("statusChangedAt", notNullValue())
                    .body("replies", hasSize(1))
                    .body("replies[0].body", equalTo("Hi!\nFriday works."))
                    .body("replies[0].sentBy.name", equalTo("Jo"));

            Mailpit.Message email = Mailpit.latestMessageTo(enquiry.getEmail());
            assertThat(email.fromAddress()).isEqualTo("enquiries@deli.test");
            assertThat(email.fromName()).isEqualTo("European Grocery Market");
            assertThat(email.subject()).isEqualTo("Re: your enquiry (" + enquiry.getType() + ")");
            assertThat(email.text()).startsWith("Hi!\nFriday works.\n\n--\nEuropean Grocery Market\n");
            assertThat(email.text()).contains(enquiry.getName() + " wrote:\n> " + enquiry.getMessage());
            assertThat(enquiries().find(enquiry.getId()).getStatus()).isEqualTo(EnquiryStatus.REPLIED);
        }

        @Test
        void sameRequestIdTwice_sendsOneEmailAndKeepsOneReply() {
            Enquiry enquiry = enquiries().create();
            User editor = user(Role.EDITOR);
            Map<String, Object> body = reply("Thanks!");

            for (int i = 0; i < 2; i++) {
                spec().withJwt(editor).withCsrf()
                        .build()
                        .body(body)
                        .when().post(ENDPOINT, enquiry.getId())
                        .then()
                        .statusCode(201)
                        .body("replies", hasSize(1));
            }

            assertThat(Mailpit.countTo(enquiry.getEmail())).isEqualTo(1);
            assertThat(enquiries().replyCount(enquiry)).isEqualTo(1);
        }

        @Test
        void blankOrTooLongBody_returns400OnBody_andSendsNothing() {
            Enquiry enquiry = enquiries().create();
            User editor = user(Role.EDITOR);

            for (String body : new String[] { "   ", "x".repeat(4001) }) {
                spec().withJwt(editor).withCsrf()
                        .build()
                        .body(reply(body))
                        .when().post(ENDPOINT, enquiry.getId())
                        .then()
                        .statusCode(400)
                        .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                        .body("errors", hasKey("body"));
            }

            assertThat(Mailpit.countTo(enquiry.getEmail())).isZero();
            assertThat(enquiries().find(enquiry.getId()).getStatus()).isEqualTo(EnquiryStatus.NEW);
        }

        @Test
        void missingRequestId_returns400OnRequestId() {
            Enquiry enquiry = enquiries().create();

            spec().withJwt(user(Role.EDITOR)).withCsrf()
                    .build()
                    .body(Map.of("body", "Hi"))
                    .when().post(ENDPOINT, enquiry.getId())
                    .then()
                    .statusCode(400)
                    .body("errors", hasKey("requestId"));
        }

        @Test
        void unknownId_returns404() {
            spec().withJwt(user(Role.EDITOR)).withCsrf()
                    .build()
                    .body(reply("Hi"))
                    .when().post(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/not-found"));
        }

        @Test
        void withoutCsrf_returns403_andSendsNothing() {
            Enquiry enquiry = enquiries().create();

            spec().withJwt(user(Role.EDITOR))
                    .build()
                    .body(reply("Hi"))
                    .when().post(ENDPOINT, enquiry.getId())
                    .then()
                    .statusCode(403)
                    .body("type", endsWith("/problems/csrf-token-invalid"));

            assertThat(Mailpit.countTo(enquiry.getEmail())).isZero();
        }
    }

    @Nested
    class WithAdminJwt {

        @Test
        void returns201() {
            Enquiry enquiry = enquiries().create();

            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(reply("Hi"))
                    .when().post(ENDPOINT, enquiry.getId())
                    .then()
                    .statusCode(201)
                    .body("status", equalTo("REPLIED"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401_andSendsNothing() {
            Enquiry enquiry = enquiries().create();

            spec().withCsrf()
                    .build()
                    .body(reply("Hi"))
                    .when().post(ENDPOINT, enquiry.getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertThat(Mailpit.countTo(enquiry.getEmail())).isZero();
        }
    }
}
