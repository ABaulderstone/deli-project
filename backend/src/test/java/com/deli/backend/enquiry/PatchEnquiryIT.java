package com.deli.backend.enquiry;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.notNullValue;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.enquiry.EnquiryFactory;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.enquiry.entities.Enquiry;
import com.deli.backend.enquiry.entities.EnquiryStatus;
import com.deli.backend.user.entities.User;

/** Any staff role changes an enquiry's status; nothing else about it can change. */
class PatchEnquiryIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/enquiries/{id}";

    @Autowired
    public PatchEnquiryIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private EnquiryFactory enquiries() {
        return getTestFixture().getEnquiryFactory();
    }

    private User user(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    @Nested
    class WithEditorJwt {

        @Test
        void newStatus_returns200AndRecordsWhen() {
            Enquiry enquiry = enquiries().create();

            spec().withJwt(user(Role.EDITOR)).withCsrf()
                    .build()
                    .body(Map.of("status", "REPLIED"))
                    .when().patch(ENDPOINT, enquiry.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/enquiry-detail.json"))
                    .body("status", equalTo("REPLIED"))
                    .body("statusChangedAt", notNullValue());

            Enquiry saved = enquiries().find(enquiry.getId());
            assertThat(saved.getStatus()).isEqualTo(EnquiryStatus.REPLIED);
            assertThat(saved.getStatusChangedAt()).isNotNull();
        }

        @Test
        void otherFields_areIgnored() {
            Enquiry enquiry = enquiries().create();

            spec().withJwt(user(Role.EDITOR)).withCsrf()
                    .build()
                    .body(Map.of("status", "CLOSED", "name", "Changed", "message", "Changed"))
                    .when().patch(ENDPOINT, enquiry.getId())
                    .then()
                    .statusCode(200)
                    .body("name", equalTo(enquiry.getName()));

            assertThat(enquiries().find(enquiry.getId()).getMessage()).isEqualTo(enquiry.getMessage());
        }

        @Test
        void unknownStatus_returns400OnStatus() {
            Enquiry enquiry = enquiries().create();

            spec().withJwt(user(Role.EDITOR)).withCsrf()
                    .build()
                    .body(Map.of("status", "ARCHIVED"))
                    .when().patch(ENDPOINT, enquiry.getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("status"));

            assertThat(enquiries().find(enquiry.getId()).getStatus()).isEqualTo(EnquiryStatus.NEW);
        }

        @Test
        void missingStatus_returns400OnStatus() {
            Enquiry enquiry = enquiries().create();

            spec().withJwt(user(Role.EDITOR)).withCsrf()
                    .build()
                    .body(Map.of())
                    .when().patch(ENDPOINT, enquiry.getId())
                    .then()
                    .statusCode(400)
                    .body("errors", hasKey("status"));
        }

        @Test
        void unknownId_returns404() {
            spec().withJwt(user(Role.EDITOR)).withCsrf()
                    .build()
                    .body(Map.of("status", "CLOSED"))
                    .when().patch(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/not-found"));
        }

        @Test
        void withoutCsrf_returns403() {
            Enquiry enquiry = enquiries().create();

            spec().withJwt(user(Role.EDITOR))
                    .build()
                    .body(Map.of("status", "CLOSED"))
                    .when().patch(ENDPOINT, enquiry.getId())
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));

            assertThat(enquiries().find(enquiry.getId()).getStatus()).isEqualTo(EnquiryStatus.NEW);
        }
    }

    @Nested
    class WithAdminJwt {

        @Test
        void returns200() {
            Enquiry enquiry = enquiries().create();

            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(Map.of("status", "CLOSED"))
                    .when().patch(ENDPOINT, enquiry.getId())
                    .then()
                    .statusCode(200)
                    .body("status", equalTo("CLOSED"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            Enquiry enquiry = enquiries().create();

            spec().withCsrf()
                    .build()
                    .body(Map.of("status", "CLOSED"))
                    .when().patch(ENDPOINT, enquiry.getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertThat(enquiries().find(enquiry.getId()).getStatus()).isEqualTo(EnquiryStatus.NEW);
        }
    }
}
