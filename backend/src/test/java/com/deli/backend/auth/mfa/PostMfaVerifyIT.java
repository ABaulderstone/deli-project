package com.deli.backend.auth.mfa;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.SetCookieHeaders;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.auth.UserMfaFactory;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

import io.restassured.response.Response;

class PostMfaVerifyIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/auth/mfa/verify";
    private static final String PASSWORD = "Password1!";

    private User maintainer;
    private byte[] secret;

    @Autowired
    public PostMfaVerifyIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @BeforeEach
    void enrolledMaintainer() {
        maintainer = getTestFixture().getUserFactory().create(
                UserFactoryOptions.builder().rawPassword(PASSWORD).role(Role.MAINTAINER).build());
        secret = getTestFixture().getUserMfaFactory().enrol(maintainer.getId());
    }

    /** Step one: the password. Returns the mfa_pending cookie value. */
    private String signInWithPassword() {
        return spec().build()
                .body(Map.of("email", maintainer.getEmail(), "password", PASSWORD))
                .when().post("/auth/login")
                .then().statusCode(200).body("status", equalTo("MFA_REQUIRED"))
                .extract().cookie("mfa_pending");
    }

    private Response verify(String pending, String code) {
        return spec().withCsrf().build()
                .cookie("mfa_pending", pending)
                .body(Map.of("code", code))
                .when().post(ENDPOINT);
    }

    @Nested
    class WithAPendingSignIn {

        @Test
        void currentCode_signsIn_andClearsThePendingCookie() {
            Response response = verify(signInWithPassword(), UserMfaFactory.currentCode(secret));

            response.then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/login-response.json"))
                    .body("status", equalTo("SIGNED_IN"));
            assertThat(SetCookieHeaders.attributes(response, "mfa_pending")).contains("Max-Age=0");
            String accessToken = response.cookie("access_token");
            assertThat(response.cookie("refresh_token")).isNotBlank();

            // the session works, and it's the maintainer's
            spec().build().cookie("access_token", accessToken)
                    .when().get("/users/current")
                    .then().statusCode(200).body("role", equalTo("MAINTAINER"));
        }

        @Test
        void sameCodeAgain_isRefusedAsAReplay() {
            String code = UserMfaFactory.currentCode(secret);
            verify(signInWithPassword(), code).then().statusCode(200);

            verify(signInWithPassword(), code)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("code"));
        }

        @Test
        void wrongCode_returns400OnCode_andSetsNoSession() {
            Response response = verify(signInWithPassword(), UserMfaFactory.wrongCode(secret));

            response.then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.code[0]",
                            equalTo("That code didn't work. Check your authenticator app and try again."));
            assertThat(response.headers().getValues("Set-Cookie"))
                    .noneMatch(header -> header.startsWith("access_token=") || header.startsWith("refresh_token="));
            assertThat(getTestFixture().getUserMfaFactory().find(maintainer.getId()).getFailedAttempts())
                    .isEqualTo(1); // counted, even though the request failed
        }

        @Test
        void fiveWrongCodes_lock_andThenEvenTheRightCodeIsRefused() {
            String pending = signInWithPassword();
            String wrong = UserMfaFactory.wrongCode(secret);
            for (int i = 0; i < 4; i++) {
                verify(pending, wrong).then().statusCode(400);
            }

            verify(pending, wrong)
                    .then()
                    .statusCode(429)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/too-many-attempts"))
                    .body("detail", equalTo("Too many wrong codes. Try again in 15 minutes."));
            verify(pending, UserMfaFactory.currentCode(secret)).then().statusCode(429);
        }

        @Test
        void recoveryCode_signsIn_once() {
            String recovery = getTestFixture().getUserMfaFactory().addRecoveryCode(maintainer.getId(), "abcdefghij");

            verify(signInWithPassword(), recovery.toUpperCase()).then().statusCode(200);
            assertThat(getTestFixture().getUserMfaFactory().unusedRecoveryCodes(maintainer.getId())).isZero();

            verify(signInWithPassword(), recovery).then().statusCode(400);
        }

        @Test
        void blankCode_returns400() {
            verify(signInWithPassword(), " ")
                    .then()
                    .statusCode(400)
                    .body("errors", hasKey("code"));
        }

        @Test
        void withoutCsrf_returns403() {
            spec().build()
                    .cookie("mfa_pending", signInWithPassword())
                    .body(Map.of("code", UserMfaFactory.currentCode(secret)))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body("type", endsWith("/problems/csrf-token-invalid"));
        }
    }

    @Nested
    class WithoutAValidPendingSignIn {

        @Test
        void noPendingCookie_returns401() {
            spec().withCsrf().build()
                    .body(Map.of("code", UserMfaFactory.currentCode(secret)))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/invalid-token"));
        }

        @Test
        void garbagePendingCookie_returns401() {
            verify("not-a-token", UserMfaFactory.currentCode(secret)).then().statusCode(401);
        }

        @Test
        void aSetupTicket_cantBeUsedToVerify() {
            User newMaintainer = getTestFixture().getUserFactory().create(
                    UserFactoryOptions.builder().rawPassword(PASSWORD).role(Role.MAINTAINER).build());
            String setupTicket = spec().build()
                    .body(Map.of("email", newMaintainer.getEmail(), "password", PASSWORD))
                    .when().post("/auth/login")
                    .then().body("status", equalTo("MFA_SETUP_REQUIRED"))
                    .extract().cookie("mfa_pending");

            verify(setupTicket, "123456").then().statusCode(401);
        }

        @Test
        void thePendingToken_isNeverASession() {
            // signed with a different key from access tokens, so it fails as one
            spec().build()
                    .cookie("access_token", signInWithPassword())
                    .when().get("/users/current")
                    .then()
                    .statusCode(401);
        }
    }
}
