package com.deli.backend.auth;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;

import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.SetCookieHeaders;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

import io.restassured.response.Response;

class PostLoginIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/auth/login";
    private static final String PASSWORD = "Password1!";

    @Autowired
    public PostLoginIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User createUser() {
        return getTestFixture().getUserFactory()
                .create(UserFactoryOptions.builder().rawPassword(PASSWORD).build());
    }

    @Nested
    class WithValidCredentials {

        @Test
        void returns200AndSetsAuthCookies() {
            User user = createUser();

            spec()
                    .build()
                    .body(Map.of("email", user.getEmail(), "password", PASSWORD))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/login-response.json"))
                    .body("status", equalTo("SIGNED_IN"))
                    .cookie("access_token", notNullValue())
                    .cookie("refresh_token", notNullValue());
        }

        @ParameterizedTest
        @ValueSource(strings = { "access_token", "refresh_token" })
        void authCookies_areSecureHttpOnlyStrictAndHostOnly(String cookieName) {
            User user = createUser();

            Response response = spec()
                    .build()
                    .body(Map.of("email", user.getEmail(), "password", PASSWORD))
                    .when().post(ENDPOINT);

            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(SetCookieHeaders.attributes(response, cookieName))
                    .contains("Secure", "HttpOnly", "SameSite=Strict", "Path=/")
                    // host-only: a Domain attribute would also send the JWT to every sibling subdomain
                    .noneMatch(attribute -> attribute.regionMatches(true, 0, "Domain=", 0, 7));
        }
    }

    /**
     * The maintainer's password only opens the second step: no session cookies, just a 5-minute
     * mfa_pending cookie scoped to /auth/mfa.
     */
    @Nested
    class AsMaintainer {

        private User createMaintainer() {
            return getTestFixture().getUserFactory().create(
                    UserFactoryOptions.builder().rawPassword(PASSWORD).role(Role.MAINTAINER).build());
        }

        @Test
        void enrolled_returnsMfaRequired_withAPendingCookieButNoSession() {
            User maintainer = createMaintainer();
            getTestFixture().getUserMfaFactory().enrol(maintainer.getId());

            Response response = spec()
                    .build()
                    .body(Map.of("email", maintainer.getEmail(), "password", PASSWORD))
                    .when().post(ENDPOINT);

            response.then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/login-response.json"))
                    .body("status", equalTo("MFA_REQUIRED"));
            assertThat(response.headers().getValues("Set-Cookie"))
                    .noneMatch(header -> header.startsWith("access_token=") || header.startsWith("refresh_token="));
            assertThat(SetCookieHeaders.attributes(response, "mfa_pending"))
                    .contains("Secure", "HttpOnly", "SameSite=Strict", "Path=/auth/mfa", "Max-Age=300")
                    .noneMatch(attribute -> attribute.regionMatches(true, 0, "Domain=", 0, 7));
        }

        @Test
        void notYetEnrolled_returnsMfaSetupRequired() {
            User maintainer = createMaintainer();

            spec()
                    .build()
                    .body(Map.of("email", maintainer.getEmail(), "password", PASSWORD))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("status", equalTo("MFA_SETUP_REQUIRED"))
                    .cookie("mfa_pending", notNullValue());
        }

        @Test
        void wrongPassword_returns401WithoutAPendingCookie() {
            User maintainer = createMaintainer();

            Response response = spec()
                    .build()
                    .body(Map.of("email", maintainer.getEmail(), "password", "wrong-password"))
                    .when().post(ENDPOINT);

            assertThat(response.statusCode()).isEqualTo(401);
            assertThat(response.headers().getValues("Set-Cookie"))
                    .noneMatch(header -> header.startsWith("mfa_pending="));
        }
    }

    /**
     * /auth/login is CSRF-exempt. What stops a cross-site page forcing a login ("login CSRF") is
     * that it only accepts application/json: a plain HTML form can only send text/plain,
     * form-urlencoded or multipart without a CORS preflight, and a foreign origin fails the
     * preflight. Keep these rejected.
     */
    @Nested
    class WithNonJsonBody {

        @ParameterizedTest
        @ValueSource(strings = { "text/plain", "application/x-www-form-urlencoded" })
        void simpleRequestContentType_returns415AndSetsNoAuthCookies(String contentType) {
            User user = createUser();

            Response response = spec()
                    .build()
                    .contentType(contentType)
                    .body("{\"email\":\"" + user.getEmail() + "\",\"password\":\"" + PASSWORD + "\"}")
                    .when().post(ENDPOINT);

            assertThat(response.statusCode()).isEqualTo(415);
            assertThat(response.headers().getValues("Set-Cookie"))
                    .noneMatch(header -> header.startsWith("access_token=") || header.startsWith("refresh_token="));
        }
    }

    @Nested
    class WithInvalidCredentials {

        @Test
        void wrongPassword_returns401WithGenericMessage() {
            User user = createUser();

            spec()
                    .build()
                    .body(Map.of("email", user.getEmail(), "password", "wrong-password"))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .contentType("application/problem+json")
                    .body("status", equalTo(401))
                    .body("type", endsWith("/problems/invalid-credentials"))
                    .body("title", equalTo("Invalid credentials"))
                    .body("detail", equalTo("Invalid email or password"))
                    .body("instance", equalTo(ENDPOINT));
        }
    }

    /** Limits from application.yml (the test profile keeps the defaults): 10 failures per email, 50 attempts per address. */
    @Nested
    class RateLimited {

        private Response login(String email, String password) {
            return spec().withCsrf().build()
                    .body(Map.of("email", email, "password", password))
                    .when().post(ENDPOINT);
        }

        @Test
        void tenWrongPasswords_lockTheEmail_evenForTheRightPassword() {
            User user = createUser();
            for (int i = 0; i < 10; i++) {
                login(user.getEmail(), "Wrong-pass1!").then().statusCode(401);
            }

            login(user.getEmail(), PASSWORD)
                    .then()
                    .statusCode(429)
                    .contentType("application/problem+json")
                    .header("Retry-After", notNullValue())
                    .header("Set-Cookie", nullValue())
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/too-many-attempts"))
                    .body("detail", startsWith("Too many sign-in attempts. Try again in"));

            // another account from the same address is unaffected
            login(createUser().getEmail(), PASSWORD).then().statusCode(200);
        }

        @Test
        void theLockIgnoresTheEmailsCase() {
            User user = createUser();
            for (int i = 0; i < 10; i++) {
                login(user.getEmail().toUpperCase(), "Wrong-pass1!").then().statusCode(401);
            }

            login(user.getEmail(), PASSWORD).then().statusCode(429);
        }

        @Test
        void aSuccessfulSignIn_clearsTheFailures() {
            User user = createUser();
            for (int i = 0; i < 9; i++) {
                login(user.getEmail(), "Wrong-pass1!").then().statusCode(401);
            }
            login(user.getEmail(), PASSWORD).then().statusCode(200);

            // a fresh allowance of 10 failures
            for (int i = 0; i < 10; i++) {
                login(user.getEmail(), "Wrong-pass1!").then().statusCode(401);
            }
            login(user.getEmail(), PASSWORD).then().statusCode(429);
        }

        @Test
        void fiftyAttemptsFromOneAddress_blockTheNextWhateverTheEmail() {
            for (int i = 0; i < 50; i++) {
                login("nobody-" + i + "@deli.test", "Wrong-pass1!").then().statusCode(401);
            }

            login(createUser().getEmail(), PASSWORD)
                    .then()
                    .statusCode(429)
                    .body("type", endsWith("/problems/too-many-attempts"));
        }
    }
}
