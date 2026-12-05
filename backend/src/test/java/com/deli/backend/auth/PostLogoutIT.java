package com.deli.backend.auth;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;

import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.entities.RefreshToken;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.SetCookieHeaders;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

import io.restassured.response.Response;

/**
 * Logout ends <b>this device's</b> session: it revokes the refresh token presented in the cookie
 * (not every session the user has) and clears the auth cookies.
 *
 * <p>It's permitAll (CSRF still required): an expired access token mustn't stop someone signing
 * out, and holding the refresh cookie is what proves the session is theirs. With no cookie, or an
 * unknown one, it still clears cookies and returns 200, so logout never fails from the user's
 * point of view.
 */
class PostLogoutIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/auth/logout";
    private static final String PASSWORD = "Password123!";

    private final RefreshTokenRepository refreshTokenRepository;

    @Autowired
    public PostLogoutIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            RefreshTokenRepository refreshTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.refreshTokenRepository = refreshTokenRepository;
    }

    private record Session(String accessToken, String refreshToken) {
    }

    private User createUser() {
        return getTestFixture().getUserFactory()
                .create(UserFactoryOptions.builder().rawPassword(PASSWORD).build());
    }

    private Session login(User user) {
        Response response = spec().withCsrf()
                .build()
                .body(Map.of("email", user.getEmail(), "password", PASSWORD))
                .when().post("/auth/login")
                .then()
                .statusCode(200)
                .extract()
                .response();
        return new Session(response.getCookie("access_token"), response.getCookie("refresh_token"));
    }

    private Response logout(Session session) {
        return spec().withCsrf()
                .build()
                .cookie("access_token", session.accessToken())
                .cookie("refresh_token", session.refreshToken())
                .when().post(ENDPOINT);
    }

    private boolean isRevoked(String rawRefreshToken) {
        RefreshToken token = refreshTokenRepository.findByTokenHash(TokenUtils.hash(rawRefreshToken)).orElseThrow();
        return token.getRevokedAt() != null;
    }

    private void assertAuthCookiesCleared(Response response) {
        for (String name : new String[] { "access_token", "refresh_token" }) {
            assertThat(SetCookieHeaders.find(response, name)).startsWith(name + "=;");
            // same attributes as when set, so the browser matches and deletes the existing cookie
            assertThat(SetCookieHeaders.attributes(response, name))
                    .contains("Max-Age=0", "Path=/", "Secure", "HttpOnly", "SameSite=Strict");
        }
    }

    @Nested
    class WithSession {

        @Test
        void returns200AndClearsAuthCookies() {
            Response response = logout(login(createUser()));

            assertThat(response.statusCode()).isEqualTo(200);
            assertAuthCookiesCleared(response);
        }

        @Test
        void revokesOnlyThisSessionsRefreshToken() {
            User user = createUser();
            Session thisDevice = login(user);
            Session otherDevice = login(user);

            logout(thisDevice).then().statusCode(200);

            assertThat(isRevoked(thisDevice.refreshToken())).isTrue();
            assertThat(isRevoked(otherDevice.refreshToken())).isFalse();
            // the other device can still refresh
            spec().withCsrf()
                    .build()
                    .cookie("refresh_token", otherDevice.refreshToken())
                    .when().post("/auth/refresh")
                    .then()
                    .statusCode(200);
        }

        @Test
        void expiredAccessToken_stillLogsOut() {
            User user = createUser();
            Session session = login(user);

            Response response = spec().withExpiredJwt(user).withCsrf()
                    .build()
                    .cookie("refresh_token", session.refreshToken())
                    .when().post(ENDPOINT);

            assertThat(response.statusCode()).isEqualTo(200);
            assertAuthCookiesCleared(response);
            assertThat(isRevoked(session.refreshToken())).isTrue();
        }
    }

    @Nested
    class WithoutRefreshCookie {

        @Test
        void withAccessToken_returns200AndClearsCookies() {
            User user = createUser();
            Session session = login(user);

            Response response = spec().withJwt(user).withCsrf()
                    .build()
                    .when().post(ENDPOINT);

            assertThat(response.statusCode()).isEqualTo(200);
            assertAuthCookiesCleared(response);
            // nothing to revoke: the existing session is untouched
            assertThat(isRevoked(session.refreshToken())).isFalse();
        }

        @Test
        void anonymous_returns200AndClearsCookies() {
            Response response = spec().withCsrf().build().when().post(ENDPOINT);

            assertThat(response.statusCode()).isEqualTo(200);
            assertAuthCookiesCleared(response);
        }
    }

    @Nested
    class WithUnknownRefreshCookie {

        @Test
        void returns200AndRevokesNothing() {
            Session someoneElse = login(createUser());

            Response response = spec().withCsrf()
                    .build()
                    .cookie("refresh_token", "totally-made-up-token")
                    .when().post(ENDPOINT);

            assertThat(response.statusCode()).isEqualTo(200);
            assertAuthCookiesCleared(response);
            assertThat(isRevoked(someoneElse.refreshToken())).isFalse();
        }
    }

    @Nested
    class WithoutCsrf {

        @Test
        void returns403AndKeepsTheSession() {
            Session session = login(createUser());

            spec()
                    .build()
                    .cookie("access_token", session.accessToken())
                    .cookie("refresh_token", session.refreshToken())
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));

            assertThat(isRevoked(session.refreshToken())).isFalse();
        }
    }
}
