package com.deli.backend.enquiry;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.enquiry.EnquiryFactory;
import com.deli.backend.common.factory.enquiry.EnquiryFactoryOptions;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.enquiry.entities.EnquiryStatus;
import com.deli.backend.user.entities.User;

/** The list, and the drain it starts: messages on the (Azurite) queue become rows first. */
class GetEnquiriesIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/enquiries";

    @Autowired
    public GetEnquiriesIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private EnquiryFactory enquiries() {
        return getTestFixture().getEnquiryFactory();
    }

    private User editor() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.EDITOR).build());
    }

    @BeforeEach
    void emptyQueues() {
        enquiries().clearQueues();
    }

    @Nested
    class WithEditorJwt {

        @Test
        void queuedMessage_isSavedAndListed_andLeavesTheQueue() {
            EnquiryMessage message = enquiries().message();
            enquiries().enqueue(message);

            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/enquiry-page.json"))
                    .body("totalElements", equalTo(1))
                    .body("content[0].name", equalTo(message.name()))
                    .body("content[0].email", equalTo(message.email()))
                    .body("content[0].phone", equalTo(message.phone()))
                    .body("content[0].type", equalTo("Hampers and gifts"))
                    .body("content[0].message", equalTo(message.message()))
                    .body("content[0].page", equalTo("/contact"))
                    .body("content[0].receivedAt", equalTo("2026-12-26T01:02:03.456Z"))
                    .body("content[0].status", equalTo("NEW"))
                    .body("content[0].statusChangedAt", nullValue());

            assertThat(enquiries().queued()).isZero();
        }

        @Test
        void sameMessageDeliveredTwice_makesOneRow() {
            EnquiryMessage message = enquiries().message();
            enquiries().enqueue(message);
            enquiries().enqueue(message);

            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("totalElements", equalTo(1));

            assertThat(enquiries().queued()).isZero();
        }

        @Test
        void unreadableMessages_goToThePoisonQueue_andTheListStillWorks() {
            enquiries().enqueueRaw("not json at all");
            Map<String, Object> missingEmail = new HashMap<>(Map.of("id", UUID.randomUUID().toString(),
                    "receivedAt", "2026-12-26T01:02:03Z", "name", "Sam", "type", "Wholesale", "message", "Hi"));
            enquiries().enqueue(missingEmail);
            enquiries().enqueue(enquiries().message());

            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("totalElements", equalTo(1));

            assertThat(enquiries().queued()).isZero();
            assertThat(enquiries().poisoned()).isEqualTo(2);
        }

        @Test
        void listsNewestFirst() {
            enquiries().create(EnquiryFactoryOptions.builder().name("Older")
                    .receivedAt(Instant.parse("2026-12-01T00:00:00Z")).build());
            enquiries().create(EnquiryFactoryOptions.builder().name("Newer")
                    .receivedAt(Instant.parse("2026-12-20T00:00:00Z")).build());

            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("content.name", contains("Newer", "Older"));
        }

        @Test
        void statusAndType_filter() {
            enquiries().create(EnquiryFactoryOptions.builder().name("New wholesale").type("Wholesale").build());
            enquiries().create(EnquiryFactoryOptions.builder().name("Replied wholesale").type("Wholesale")
                    .status(EnquiryStatus.REPLIED).build());
            enquiries().create(EnquiryFactoryOptions.builder().name("New hamper").type("Hampers and gifts").build());

            spec().withJwt(editor())
                    .build()
                    .queryParam("status", "NEW")
                    .queryParam("type", "Wholesale")
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("content.name", contains("New wholesale"));
        }

        @Test
        void pageAndSize_returnThatSlice() {
            for (int day = 1; day <= 3; day++) {
                enquiries().create(EnquiryFactoryOptions.builder().name("Day " + day)
                        .receivedAt(Instant.parse("2026-12-0" + day + "T00:00:00Z")).build());
            }

            spec().withJwt(editor())
                    .build()
                    .queryParam("page", 2)
                    .queryParam("size", 2)
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/enquiry-page.json"))
                    .body("content.name", contains("Day 1"))
                    .body("page", equalTo(2))
                    .body("totalElements", equalTo(3))
                    .body("previousPage", equalTo(1))
                    .body("nextPage", nullValue());
        }

        @ParameterizedTest
        @CsvSource({ "status, OPEN", "size, 0", "size, 101", "page, 0" })
        void invalidParam_returns400OnThatParam(String name, String value) {
            spec().withJwt(editor())
                    .build()
                    .queryParam(name, value)
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("type", endsWith("/problems/validation-error"))
                    .body("errors", hasKey(name));
        }
    }

    @Nested
    class WithAdminJwt {

        @Test
        void returns200() {
            enquiries().create();
            User admin = getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build());

            spec().withJwt(admin)
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("totalElements", equalTo(1));
        }
    }

    @Nested
    class WithNonStaffRole {

        @Test
        void returns403() {
            spec().withJwtForRole("CUSTOMER")
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(editor())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401_andDoesNotDrain() {
            enquiries().enqueue(enquiries().message());

            spec()
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertThat(enquiries().queued()).isEqualTo(1);
            assertThat(enquiries().repoEmpty()).isTrue();
        }
    }
}
