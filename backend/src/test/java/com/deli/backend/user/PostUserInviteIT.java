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

class PostUserInviteIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/users/{id}/invite";

    @Autowired
    public PostUserInviteIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @BeforeEach
    void clearMail() {
        Mailpit.clear();
    }

    private User create(Role role, boolean invitePending) {
        return getTestFixture().getUserFactory()
                .create(UserFactoryOptions.builder().role(role).invitePending(invitePending).build());
    }

    @Nested
    class WithAdminJwt {

        @Test
        void pendingEditor_returns204_andEmailsTheInviteAgain() {
            User invited = create(Role.EDITOR, true);

            spec().withJwt(create(Role.ADMIN, false)).withCsrf().build()
                    .when().post(ENDPOINT, invited.getId())
                    .then().statusCode(204).body(emptyString());

            assertThat(Mailpit.latestRecipient()).isEqualTo(invited.getEmail());
            assertThat(Mailpit.latestSubject()).isEqualTo("You've been invited to Deli CRM");
        }

        @Test
        void someoneWhoAlreadySetAPassword_returns409() {
            spec().withJwt(create(Role.ADMIN, false)).withCsrf().build()
                    .when().post(ENDPOINT, create(Role.EDITOR, false).getId())
                    .then()
                    .statusCode(409)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("detail", endsWith("Send a password reset instead."));
            assertThat(Mailpit.count()).isZero();
        }

        @Test
        void aPendingAdmin_returns403() {
            spec().withJwt(create(Role.ADMIN, false)).withCsrf().build()
                    .when().post(ENDPOINT, create(Role.ADMIN, true).getId())
                    .then().statusCode(403).body("type", endsWith("/problems/access-denied"));
        }
    }

    @Nested
    class WithMaintainerJwt {

        @Test
        void aPendingAdmin_returns204() {
            spec().withJwt(create(Role.MAINTAINER, false)).withCsrf().build()
                    .when().post(ENDPOINT, create(Role.ADMIN, true).getId())
                    .then().statusCode(204);
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void returns403() {
            spec().withJwt(create(Role.EDITOR, false)).withCsrf().build()
                    .when().post(ENDPOINT, create(Role.EDITOR, true).getId())
                    .then().statusCode(403);
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().withCsrf().build()
                    .when().post(ENDPOINT, create(Role.EDITOR, true).getId())
                    .then().statusCode(401);
        }
    }
}
