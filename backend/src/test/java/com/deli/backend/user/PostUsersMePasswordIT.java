package com.deli.backend.user;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasKey;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.RefreshTokenRepository;
import com.deli.backend.auth.TokenUtils;
import com.deli.backend.auth.entities.RevocationReason;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.Mailpit;
import com.deli.backend.common.SignIn;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

import io.restassured.response.Response;

class PostUsersMePasswordIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/users/me/password";
    private static final String PASSWORD = "Current-pass1!";
    private static final String NEW_PASSWORD = "Brand-new-pass2!";

    private final RefreshTokenRepository refreshTokens;

    @Autowired
    public PostUsersMePasswordIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository, RefreshTokenRepository refreshTokens) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.refreshTokens = refreshTokens;
    }

    @BeforeEach
    void clearMail() {
        Mailpit.clear();
    }

    private User user() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().rawPassword(PASSWORD).build());
    }

    private SignIn signIn(User user, String password) {
        return SignIn.as(spec().withCsrf().build(), user.getEmail(), password);
    }

    private Response change(SignIn session, String current, String next) {
        return session.cookies(spec().withCsrf().build())
                .body(Map.of("currentPassword", current, "newPassword", next))
                .when().post(ENDPOINT);
    }

    private int loginStatus(User user, String password) {
        return spec().withCsrf().build()
                .body(Map.of("email", user.getEmail(), "password", password))
                .when().post("/auth/login")
                .then().extract().statusCode();
    }

    @Nested
    class WithValidSession {

        @Test
        void correctCurrentPassword_returns204ChangesItAndEndsOnlyTheOtherSessions() {
            User user = user();
            SignIn thisDevice = signIn(user, PASSWORD);
            SignIn otherDevice = signIn(user, PASSWORD);

            change(thisDevice, PASSWORD, NEW_PASSWORD).then().statusCode(204);

            assertThat(loginStatus(user, NEW_PASSWORD)).isEqualTo(200);
            assertThat(loginStatus(user, PASSWORD)).isEqualTo(401);
            // this device stays signed in; the other one is out, without being treated as theft
            thisDevice.refresh(spec().withCsrf().build()).then().statusCode(200);
            otherDevice.refresh(spec().withCsrf().build()).then().statusCode(401)
                    .body("type", endsWith("/problems/invalid-token"));
            assertThat(refreshTokens.findByTokenHash(TokenUtils.hash(otherDevice.refreshToken())).orElseThrow()
                    .getRevokedReason()).isEqualTo(RevocationReason.PASSWORD_CHANGED);
            assertThat(Mailpit.latestSubjectTo(user.getEmail())).isEqualTo("Your Deli CRM password was changed");
        }

        @Test
        void wrongCurrentPassword_returns400OnCurrentPasswordAndChangesNothing() {
            User user = user();

            change(signIn(user, PASSWORD), "Not-my-pass1!", NEW_PASSWORD)
                    .then()
                    .statusCode(400)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("currentPassword"));

            assertThat(loginStatus(user, PASSWORD)).isEqualTo(200);
            assertThat(Mailpit.countTo(user.getEmail())).isZero();
        }

        @Test
        void fiveWrongInARow_returns429AndLocksEvenTheRightPassword() {
            User user = user();
            SignIn session = signIn(user, PASSWORD);
            for (int i = 0; i < 4; i++) {
                change(session, "Not-my-pass1!", NEW_PASSWORD).then().statusCode(400);
            }

            change(session, "Not-my-pass1!", NEW_PASSWORD)
                    .then()
                    .statusCode(429)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/too-many-attempts"));
            change(session, PASSWORD, NEW_PASSWORD).then().statusCode(429);

            assertThat(loginStatus(user, PASSWORD)).isEqualTo(200);
        }

        @Test
        void weakNewPassword_returns400OnNewPassword() {
            change(signIn(user(), PASSWORD), PASSWORD, "short")
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("newPassword"));
        }

        @Test
        void newPasswordSameAsCurrent_returns400OnNewPassword() {
            change(signIn(user(), PASSWORD), PASSWORD, PASSWORD)
                    .then()
                    .statusCode(400)
                    .body("errors", hasKey("newPassword"));
        }

        @Test
        void withoutCsrf_returns403CsrfTokenInvalid() {
            signIn(user(), PASSWORD).cookies(spec().build())
                    .body(Map.of("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body("type", endsWith("/problems/csrf-token-invalid"));
        }
    }

    @Nested
    class WithValidJwtButNoRefreshCookie {

        @Test
        void endsEverySession() {
            User user = user();
            SignIn session = signIn(user, PASSWORD);

            spec().withJwt(user).withCsrf()
                    .build()
                    .body(Map.of("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(204);

            session.refresh(spec().withCsrf().build()).then().statusCode(401);
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().withCsrf()
                    .build()
                    .body(Map.of("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
