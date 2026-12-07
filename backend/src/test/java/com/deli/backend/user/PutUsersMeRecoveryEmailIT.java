package com.deli.backend.user;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;

import java.util.HashMap;
import java.util.Map;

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

import io.restassured.response.Response;

class PutUsersMeRecoveryEmailIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/users/me/recovery-email";
    private static final String PASSWORD = "Current-pass1!";

    private final UserRepository users;

    @Autowired
    public PutUsersMeRecoveryEmailIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository, UserRepository users) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.users = users;
    }

    @BeforeEach
    void clearMail() {
        Mailpit.clear();
    }

    private User user(String recoveryEmail) {
        var options = UserFactoryOptions.builder().rawPassword(PASSWORD).recoveryEmailVerified(true);
        return getTestFixture().getUserFactory()
                .create((recoveryEmail == null ? options.noRecoveryEmail() : options.recoveryEmail(recoveryEmail))
                        .build());
    }

    private Response put(User user, String recoveryEmail, String currentPassword) {
        Map<String, String> body = new HashMap<>();
        body.put("recoveryEmail", recoveryEmail);
        body.put("currentPassword", currentPassword);
        return spec().withJwt(user).withCsrf().build().body(body).when().put(ENDPOINT);
    }

    @Nested
    class WithEditorJwt {

        @Test
        void newAddress_returns200UnconfirmedAndEmailsBothAddresses() {
            User user = user("old@home.test");

            put(user, "  New@Home.test ", PASSWORD)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/user.json"))
                    .body("recoveryEmail", equalTo("new@home.test"))
                    .body("recoveryEmailVerified", equalTo(false));

            // a link to confirm the new address, and a notice to the sign-in address
            assertThat(Mailpit.latestTokenTo("new@home.test")).isNotBlank();
            assertThat(Mailpit.latestSubjectTo(user.getEmail()))
                    .isEqualTo("Your Deli CRM recovery email was changed");
            assertThat(Mailpit.countTo("old@home.test")).isZero();
        }

        @Test
        void settingOneForTheFirstTime_works() {
            User user = user(null);

            put(user, "first@home.test", PASSWORD)
                    .then()
                    .statusCode(200)
                    .body("recoveryEmail", equalTo("first@home.test"));
        }

        @Test
        void blank_removesItAndSendsANotice() {
            User user = user("old@home.test");

            put(user, "", PASSWORD)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/user.json"))
                    .body("recoveryEmail", nullValue())
                    .body("recoveryEmailVerified", equalTo(false));

            assertThat(Mailpit.latestSubjectTo(user.getEmail()))
                    .isEqualTo("Your Deli CRM recovery email was changed");
        }

        @Test
        void sameAddress_keepsItConfirmedAndSendsNothing() {
            User user = user("old@home.test");

            put(user, "OLD@home.test", PASSWORD)
                    .then()
                    .statusCode(200)
                    .body("recoveryEmailVerified", equalTo(true));

            assertThat(Mailpit.count()).isZero();
        }

        @Test
        void wrongCurrentPassword_returns400AndChangesNothing() {
            User user = user("old@home.test");

            put(user, "attacker@evil.test", "Not-my-pass1!")
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("currentPassword"));

            assertThat(users.findById(user.getId()).orElseThrow().getRecoveryEmail()).isEqualTo("old@home.test");
            assertThat(Mailpit.count()).isZero();
        }

        @Test
        void theSignInEmail_returns400OnRecoveryEmail() {
            User user = user(null);

            put(user, user.getEmail().toUpperCase(), PASSWORD)
                    .then()
                    .statusCode(400)
                    .body("errors", hasKey("recoveryEmail"));
        }

        @Test
        void notAnEmail_returns400OnRecoveryEmail() {
            put(user(null), "not-an-email", PASSWORD)
                    .then()
                    .statusCode(400)
                    .body("errors", hasKey("recoveryEmail"));
        }

        @Test
        void missingFields_return400OnEach() {
            put(user(null), null, null)
                    .then()
                    .statusCode(400)
                    .body("errors", hasKey("recoveryEmail"))
                    .body("errors", hasKey("currentPassword"));
        }

        @Test
        void withoutCsrf_returns403CsrfTokenInvalid() {
            spec().withJwt(user(null))
                    .build()
                    .body(Map.of("recoveryEmail", "x@home.test", "currentPassword", PASSWORD))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body("type", endsWith("/problems/csrf-token-invalid"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().withCsrf()
                    .build()
                    .body(Map.of("recoveryEmail", "x@home.test", "currentPassword", PASSWORD))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
