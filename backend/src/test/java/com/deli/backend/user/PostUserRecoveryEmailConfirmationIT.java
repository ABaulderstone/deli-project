package com.deli.backend.user;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.endsWith;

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
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

class PostUserRecoveryEmailConfirmationIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/users/{id}/recovery-email/confirmation";

    @Autowired
    public PostUserRecoveryEmailConfirmationIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @BeforeEach
    void clearMail() {
        Mailpit.clear();
    }

    private User create(Role role, String recoveryEmail, boolean verified) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder()
                .role(role).recoveryEmail(recoveryEmail).recoveryEmailVerified(verified).build());
    }

    private User create(Role role) {
        return create(role, null, false);
    }

    @Nested
    class WithAdminJwt {

        @Test
        void unconfirmedEditor_returns204_andEmailsTheRecoveryAddress() {
            User editor = create(Role.EDITOR, "ed@home.example", false);

            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .when().post(ENDPOINT, editor.getId())
                    .then().statusCode(204).body(emptyString());

            assertThat(Mailpit.latestRecipient()).isEqualTo("ed@home.example");
            assertThat(Mailpit.latestSubject()).isEqualTo("Confirm your recovery email for Deli CRM");
        }

        @Test
        void alreadyConfirmed_returns409() {
            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .when().post(ENDPOINT, create(Role.EDITOR, "ed@home.example", true).getId())
                    .then()
                    .statusCode(409)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("detail", endsWith("recovery email is already confirmed."));
            assertThat(Mailpit.count()).isZero();
        }

        @Test
        void theSupportAccount_returns403() {
            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .when().post(ENDPOINT, create(Role.MAINTAINER, "support@home.example", false).getId())
                    .then().statusCode(403).body("type", endsWith("/problems/access-denied"));
        }

        @Test
        void withoutCsrf_returns403() {
            spec().withJwt(create(Role.ADMIN)).build()
                    .when().post(ENDPOINT, create(Role.EDITOR, "ed@home.example", false).getId())
                    .then().statusCode(403).body("type", endsWith("/problems/csrf-token-invalid"));
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void returns403() {
            spec().withJwt(create(Role.EDITOR)).withCsrf().build()
                    .when().post(ENDPOINT, create(Role.EDITOR, "ed@home.example", false).getId())
                    .then().statusCode(403);
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().withCsrf().build()
                    .when().post(ENDPOINT, create(Role.EDITOR, "ed@home.example", false).getId())
                    .then().statusCode(401);
        }
    }
}
