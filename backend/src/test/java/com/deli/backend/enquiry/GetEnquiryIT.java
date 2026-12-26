package com.deli.backend.enquiry;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.enquiry.entities.Enquiry;
import com.deli.backend.user.entities.User;

class GetEnquiryIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/enquiries/{id}";

    @Autowired
    public GetEnquiryIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User editor() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.EDITOR).build());
    }

    @Nested
    class WithEditorJwt {

        @Test
        void existing_returns200() {
            Enquiry enquiry = getTestFixture().getEnquiryFactory().create();

            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT, enquiry.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/enquiry-detail.json"))
                    .body("id", equalTo(enquiry.getId().toString()))
                    .body("name", equalTo(enquiry.getName()))
                    .body("status", equalTo("NEW"));
        }

        @Test
        void withReplies_listsThemOldestFirstWithWhoSentThem() {
            Enquiry enquiry = getTestFixture().getEnquiryFactory().create();
            User jo = getTestFixture().getUserFactory().create(UserFactoryOptions.builder().name("Jo").build());
            getTestFixture().getEnquiryFactory().createReply(enquiry, jo, "Second", Instant.parse("2026-12-26T02:00:00Z"));
            getTestFixture().getEnquiryFactory().createReply(enquiry, jo, "First", Instant.parse("2026-12-26T01:00:00Z"));

            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT, enquiry.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/enquiry-detail.json"))
                    .body("replies.body", contains("First", "Second"))
                    .body("replies[0].sentBy.name", equalTo("Jo"))
                    .body("canReply", equalTo(true));
        }

        @Test
        void unknownId_returns404() {
            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/not-found"))
                    .body("detail", equalTo("Enquiry not found"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec()
                    .build()
                    .when().get(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
