package com.deli.backend.auth;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.entities.RefreshToken;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

import io.restassured.response.Response;

class PostRefreshIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/auth/refresh";
    private static final String PASSWORD = "Password123!";

    private final RefreshTokenRepository refreshTokenRepository;

    @Autowired
    public PostRefreshIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            RefreshTokenRepository refreshTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.refreshTokenRepository = refreshTokenRepository;
    }

    /** Pretends the token was revoked {@code ago} in the past, to step outside the grace window. */
    private void backdateRevocation(String rawRefreshToken, Duration ago) {
        RefreshToken token = refreshTokenRepository.findByTokenHash(TokenUtils.hash(rawRefreshToken)).orElseThrow();
        token.setRevokedAt(Instant.now().minus(ago));
        refreshTokenRepository.saveAndFlush(token);
    }

    private User createUser() {
        return getTestFixture().getUserFactory()
                .create(UserFactoryOptions.builder().rawPassword(PASSWORD).build());
    }

    private Response login(User user) {
        return spec().withCsrf()
                .build()
                .body(Map.of("email", user.getEmail(), "password", PASSWORD))
                .when().post("/auth/login")
                .then()
                .statusCode(200)
                .extract()
                .response();
    }

    private Response refresh(String refreshToken) {
        return spec().withCsrf()
                .build()
                .cookie("refresh_token", refreshToken)
                .when().post(ENDPOINT);
    }

    @Nested
    class WithValidRefreshToken {

        @Test
        void rotatesCookiesAndReturns200() {
            Response loginResponse = login(createUser());
            String oldRefreshToken = loginResponse.getCookie("refresh_token");
            String oldAccessToken = loginResponse.getCookie("access_token");

            Response refreshResponse = refresh(oldRefreshToken)
                    .then()
                    .statusCode(200)
                    .extract()
                    .response();

            assertThat(refreshResponse.getCookie("refresh_token")).isNotNull().isNotEqualTo(oldRefreshToken);
            assertThat(refreshResponse.getCookie("access_token")).isNotNull().isNotEqualTo(oldAccessToken);
        }

        @Test
        void userDeleted_returns401() {
            User user = createUser();
            String refreshToken = login(user).getCookie("refresh_token");

            getTestFixture().getUserFactory().deleteById(user.getId());

            refresh(refreshToken).then().statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithReusedRefreshToken {

        private String rotate(String refreshToken) {
            return refresh(refreshToken).then().statusCode(200).extract().cookie("refresh_token");
        }

        @Test
        void withinGracePeriod_returns401InvalidTokenAndKeepsTheSession() {
            // e.g. two tabs refreshing with the same cookie, or a lost refresh response
            String original = login(createUser()).getCookie("refresh_token");
            String rotated = rotate(original);

            refresh(original).then().statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/invalid-token"));

            // nothing was revoked: the session carries on with the rotated token
            refresh(rotated).then().statusCode(200);
        }

        @Test
        void afterGracePeriod_returns401AndRevokesAllSessions() {
            User user = createUser();
            String original = login(user).getCookie("refresh_token");
            String rotated = rotate(original);
            String otherDevice = login(user).getCookie("refresh_token");
            backdateRevocation(original, Duration.ofMinutes(5));

            refresh(original).then().statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/token-reuse-detected"));

            // reuse detection ends every session for the user
            refresh(rotated).then().statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
            refresh(otherDevice).then().statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }

        @Test
        void afterLogout_returns401InvalidTokenAndKeepsOtherSessions() {
            User user = createUser();
            Response thisDevice = login(user);
            String otherDevice = login(user).getCookie("refresh_token");
            spec().withCsrf()
                    .build()
                    .cookie("refresh_token", thisDevice.getCookie("refresh_token"))
                    .when().post("/auth/logout")
                    .then().statusCode(200);

            // e.g. the logout response was lost and the old cookie is still around
            refresh(thisDevice.getCookie("refresh_token")).then().statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/invalid-token"));

            refresh(otherDevice).then().statusCode(200);
        }
    }

    @Nested
    class WithUnknownRefreshToken {

        @Test
        void returns401() {
            refresh("totally-made-up-token").then().statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutRefreshToken {

        @Test
        void returns400() {
            spec().withCsrf()
                    .build()
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json")); // @CookieValue is required by default — MissingRequestCookieException
        }
    }
}
