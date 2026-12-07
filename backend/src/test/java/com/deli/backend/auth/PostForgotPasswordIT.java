package com.deli.backend.auth;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.Mailpit;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

class PostForgotPasswordIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/auth/forgot-password";

    @Autowired
    public PostForgotPasswordIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @AfterEach
    void clearMailpit() {
        Mailpit.clear();
    }

    @Nested
    class ForExistingUser {

        @Test
        void sendsResetEmailAndReturns200() {
            User user = getTestFixture().getUserFactory().create();

            spec().withCsrf()
                    .build()
                    .body(Map.of("email", user.getEmail(), "useRecoveryEmail", false))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(200);

            assertThat(Mailpit.latestRecipient()).isEqualTo(user.getEmail());
        }

        @Test
        void useRecoveryEmail_whenConfirmed_sendsItThere() {
            User user = getTestFixture().getUserFactory().create(UserFactoryOptions.builder()
                    .recoveryEmail("confirmed@home.example").recoveryEmailVerified(true).build());

            spec().withCsrf().build()
                    .body(Map.of("email", user.getEmail(), "useRecoveryEmail", true))
                    .when().post(ENDPOINT)
                    .then().statusCode(200);

            assertThat(Mailpit.latestRecipient()).isEqualTo("confirmed@home.example");
        }

        @Test
        void useRecoveryEmail_whenNotConfirmed_sendsToTheSignInEmailInstead() {
            User user = getTestFixture().getUserFactory().create(UserFactoryOptions.builder()
                    .recoveryEmail("unconfirmed@home.example").recoveryEmailVerified(false).build());

            spec().withCsrf().build()
                    .body(Map.of("email", user.getEmail(), "useRecoveryEmail", true))
                    .when().post(ENDPOINT)
                    .then().statusCode(200);

            assertThat(Mailpit.latestRecipient()).isEqualTo(user.getEmail());
            assertThat(Mailpit.countTo("unconfirmed@home.example")).isZero();
        }
    }

    @Nested
    class ForNonexistentUser {

        @Test
        void stillReturns200() {
            spec().withCsrf()
                    .build()
                    .body(Map.of("email", "nobody@nowhere.com", "useRecoveryEmail", false))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(200); // no enumeration — same response either way
        }
    }

    /** Limits from application.yml: 3 requests per email and 20 per address, each per hour. */
    @Nested
    class RateLimited {

        private io.restassured.response.Response request(String email) {
            return spec().withCsrf().build()
                    .body(Map.of("email", email, "useRecoveryEmail", false))
                    .when().post(ENDPOINT);
        }

        @Test
        void aFourthRequestForOneEmail_returns429AndSendsNothing() {
            User user = getTestFixture().getUserFactory().create();
            for (int i = 0; i < 3; i++) {
                request(user.getEmail()).then().statusCode(200);
            }
            Mailpit.clear();

            request(user.getEmail())
                    .then()
                    .statusCode(429)
                    .header("Retry-After", org.hamcrest.Matchers.notNullValue())
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", org.hamcrest.Matchers.endsWith("/problems/too-many-attempts"))
                    .body("detail", org.hamcrest.Matchers.startsWith("Too many password reset requests."));
            assertThat(Mailpit.count()).isZero();
        }

        @Test
        void anEmailWithNoAccount_isLimitedTheSameWay() {
            // so a 429 says nothing about which emails exist
            for (int i = 0; i < 3; i++) {
                request("nobody@deli.test").then().statusCode(200);
            }

            request("nobody@deli.test").then().statusCode(429);
        }

        @Test
        void twentyRequestsFromOneAddress_blockTheNextWhateverTheEmail() {
            for (int i = 0; i < 20; i++) {
                request("nobody-" + i + "@deli.test").then().statusCode(200);
            }

            request(getTestFixture().getUserFactory().create().getEmail()).then().statusCode(429);
        }
    }
}
