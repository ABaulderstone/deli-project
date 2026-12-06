package com.deli.backend.auth;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasKey;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.Mailpit;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.UserRepository;
import com.deli.backend.user.entities.User;

/**
 * The link emailed to a new recovery email. Tokens are made the real way: an admin sets the
 * address with PATCH /users/{id}, and the token is read from the email in Mailpit.
 */
class PostConfirmRecoveryEmailIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/auth/confirm-recovery-email";

    private final UserRepository userRepository;

    @Autowired
    public PostConfirmRecoveryEmailIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository, UserRepository userRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.userRepository = userRepository;
    }

    @BeforeEach
    void clearMail() {
        Mailpit.clear();
    }

    private User admin() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build());
    }

    /** An editor whose recovery email is about to be replaced (so it starts unconfirmed). */
    private User editor() {
        return getTestFixture().getUserFactory()
                .create(UserFactoryOptions.builder().recoveryEmail("before@home.example").build());
    }

    /** Sets the editor's recovery email as an admin would, and returns the emailed token. */
    private String setRecoveryEmail(User editor, String address) {
        spec().withJwt(admin()).withCsrf().build()
                .body(Map.of("recoveryEmail", address))
                .when().patch("/users/{id}", editor.getId())
                .then().statusCode(200);
        return Mailpit.latestTokenTo(address);
    }

    private User reload(User user) {
        return userRepository.findById(user.getId()).orElseThrow();
    }

    @Nested
    class WithoutJwt {

        @Test
        void validLink_returns204_andConfirmsTheAddress() {
            User editor = editor();
            String token = setRecoveryEmail(editor, "sam@home.example");

            spec().withCsrf().build()
                    .body(Map.of("token", token))
                    .when().post(ENDPOINT)
                    .then().statusCode(204).body(emptyString());

            assertThat(reload(editor).isRecoveryEmailVerified()).isTrue();
        }

        @Test
        void afterConfirming_forgotPasswordCanUseTheRecoveryEmail() {
            User editor = editor();
            spec().withCsrf().build()
                    .body(Map.of("token", setRecoveryEmail(editor, "sam@home.example")))
                    .when().post(ENDPOINT)
                    .then().statusCode(204);
            Mailpit.clear();

            spec().withCsrf().build()
                    .body(Map.of("email", editor.getEmail(), "useRecoveryEmail", true))
                    .when().post("/auth/forgot-password")
                    .then().statusCode(200);

            assertThat(Mailpit.latestRecipient()).isEqualTo("sam@home.example");
        }

        @Test
        void theSameLinkTwice_returns401TheSecondTime() {
            String token = setRecoveryEmail(editor(), "sam@home.example");
            spec().withCsrf().build().body(Map.of("token", token)).when().post(ENDPOINT).then().statusCode(204);

            spec().withCsrf().build()
                    .body(Map.of("token", token))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/invalid-token"));
        }

        @Test
        void aLinkForAnAddressThatsSinceChanged_returns401_andConfirmsNothing() {
            User editor = editor();
            String oldToken = setRecoveryEmail(editor, "first@home.example");
            setRecoveryEmail(editor, "second@home.example");

            spec().withCsrf().build()
                    .body(Map.of("token", oldToken))
                    .when().post(ENDPOINT)
                    .then().statusCode(401).body("type", endsWith("/problems/invalid-token"));

            assertThat(reload(editor).isRecoveryEmailVerified()).isFalse();
        }

        @Test
        void unknownToken_returns401() {
            spec().withCsrf().build()
                    .body(Map.of("token", "not-a-real-token"))
                    .when().post(ENDPOINT)
                    .then().statusCode(401).body("type", endsWith("/problems/invalid-token"));
        }

        @Test
        void blankToken_returns400() {
            spec().withCsrf().build()
                    .body(Map.of("token", " "))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("token"));
        }

        @Test
        void withoutCsrf_returns403() {
            spec().build()
                    .body(Map.of("token", "anything"))
                    .when().post(ENDPOINT)
                    .then().statusCode(403).body("type", endsWith("/problems/csrf-token-invalid"));
        }
    }
}
