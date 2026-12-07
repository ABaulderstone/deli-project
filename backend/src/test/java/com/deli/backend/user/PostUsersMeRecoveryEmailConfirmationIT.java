package com.deli.backend.user;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.Mailpit;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

class PostUsersMeRecoveryEmailConfirmationIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/users/me/recovery-email/confirmation";

    @Autowired
    public PostUsersMeRecoveryEmailConfirmationIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @BeforeEach
    void clearMail() {
        Mailpit.clear();
    }

    @Nested
    class WithEditorJwt {

        @Test
        void unconfirmed_returns204AndSendsALink() {
            User user = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().recoveryEmail("me@home.test").build());

            spec().withJwt(user).withCsrf().build().when().post(ENDPOINT).then().statusCode(204);

            assertThat(Mailpit.latestTokenTo("me@home.test")).isNotBlank();
        }

        @Test
        void noRecoveryEmail_returns409() {
            User user = getTestFixture().getUserFactory().create(UserFactoryOptions.builder().noRecoveryEmail().build());

            spec().withJwt(user).withCsrf().build().when().post(ENDPOINT)
                    .then()
                    .statusCode(409)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/conflict"));
        }

        @Test
        void alreadyConfirmed_returns409AndSendsNothing() {
            User user = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().recoveryEmailVerified(true).build());

            spec().withJwt(user).withCsrf().build().when().post(ENDPOINT).then().statusCode(409);

            assertThat(Mailpit.count()).isZero();
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().withCsrf().build().when().post(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
