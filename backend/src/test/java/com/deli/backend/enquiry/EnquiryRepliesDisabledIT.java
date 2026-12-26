package com.deli.backend.enquiry;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.test.context.TestPropertySource;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.Mailpit;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.enquiry.entities.Enquiry;
import com.deli.backend.user.entities.User;

/** Where the stage sends no email (staging): canReply is false and a reply is refused. Own context. */
@TestPropertySource(properties = "app.enquiries.replies.enabled=false")
class EnquiryRepliesDisabledIT extends IntegrationTestSuite {

    @Autowired
    public EnquiryRepliesDisabledIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @Test
    void detailSaysCanReplyFalse_andAReplyIs409() {
        Mailpit.clear();
        Enquiry enquiry = getTestFixture().getEnquiryFactory().create();
        User editor = getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.EDITOR).build());

        spec().withJwt(editor)
                .build()
                .when().get("/enquiries/{id}", enquiry.getId())
                .then()
                .statusCode(200)
                .body("canReply", equalTo(false));

        spec().withJwt(editor).withCsrf()
                .build()
                .body(Map.of("body", "Hi", "requestId", UUID.randomUUID().toString()))
                .when().post("/enquiries/{id}/replies", enquiry.getId())
                .then()
                .statusCode(409)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/conflict"));

        assertThat(Mailpit.countTo(enquiry.getEmail())).isZero();
    }
}
