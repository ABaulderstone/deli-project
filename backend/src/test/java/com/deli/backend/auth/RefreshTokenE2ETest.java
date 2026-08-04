package com.deli.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.common.E2ETestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.config.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

import io.restassured.response.Response;

class RefreshTokenE2ETest extends E2ETestSuite {

        @Autowired
        public RefreshTokenE2ETest(TestFixture testFixture, JwtService jwtService,
                        CsrfTokenRepository csrfTokenRepository) {
                super(testFixture, jwtService, csrfTokenRepository);
        }

        @Test
        void refresh_validToken_rotatesCookiesAndReturns200() {
                var options = new UserFactoryOptions();
                options.setRawPassword("Password123!");
                User user = getTestFixture().getUserFactory().create(
                                options);

                Response loginResponse = spec().withCsrf()
                                .build()
                                .body(Map.of("email", user.getEmail(), "password", "Password123!"))
                                .when().post("/auth/login")
                                .then()
                                .statusCode(200)
                                .extract()
                                .response();

                String oldRefreshToken = loginResponse.getCookie("refresh_token");
                String oldAccessToken = loginResponse.getCookie("access_token");

                Response refreshResponse = spec().withCsrf()
                                .build()
                                .cookie("refresh_token", oldRefreshToken)
                                .when().post("/auth/refresh")
                                .then()
                                .statusCode(200)
                                .extract()
                                .response();

                String newRefreshToken = refreshResponse.getCookie("refresh_token");
                String newAccessToken = refreshResponse.getCookie("access_token");

                assertThat(newRefreshToken).isNotNull().isNotEqualTo(oldRefreshToken);
                assertThat(newAccessToken).isNotNull().isNotEqualTo(oldAccessToken);
        }

        @Test
        void refresh_missingCookie_returns400() {
                spec().withCsrf()
                                .build()
                                .when().post("/auth/refresh")
                                .then()
                                .statusCode(400); // @CookieValue is required by default — MissingRequestCookieException
        }

        @Test
        void refresh_unknownToken_returns401() {
                spec().withCsrf()
                                .build()
                                .cookie("refresh_token", "totally-made-up-token")
                                .when().post("/auth/refresh")
                                .then()
                                .statusCode(401);
        }

        @Test
        void refresh_reusedToken_returns401AndRevokesAllSessions() {
                var options = new UserFactoryOptions();
                options.setRawPassword("Password123!");
                User user = getTestFixture().getUserFactory().create(
                                options);

                Response loginResponse = spec().withCsrf()
                                .build()
                                .body(Map.of("email", user.getEmail(), "password", "Password123!"))
                                .when().post("/auth/login")
                                .then()
                                .statusCode(200)
                                .extract()
                                .response();

                String originalRefreshToken = loginResponse.getCookie("refresh_token");

                // first use — rotates successfully
                Response firstRefresh = spec().withCsrf()
                                .build()
                                .cookie("refresh_token", originalRefreshToken)
                                .when().post("/auth/refresh")
                                .then()
                                .statusCode(200)
                                .extract()
                                .response();

                String rotatedRefreshToken = firstRefresh.getCookie("refresh_token");

                // reuse the ORIGINAL (now-revoked) token — should be detected as reuse
                spec().withCsrf()
                                .build()
                                .cookie("refresh_token", originalRefreshToken)
                                .when().post("/auth/refresh")
                                .then()
                                .statusCode(401);

                // the legitimate rotated token should now ALSO be dead —
                // reuse detection revokes ALL sessions for the user, including the "real" one
                spec().withCsrf()
                                .build()
                                .cookie("refresh_token", rotatedRefreshToken)
                                .when().post("/auth/refresh")
                                .then()
                                .statusCode(401);
        }

        @Test
        void refresh_deletedUser_returns401() {
                var options = new UserFactoryOptions();
                options.setRawPassword("Password123!");
                User user = getTestFixture().getUserFactory().create(
                                options);

                Response loginResponse = spec().withCsrf()
                                .build()
                                .body(Map.of("email", user.getEmail(), "password", "Password123!"))
                                .when().post("/auth/login")
                                .then()
                                .statusCode(200)
                                .extract()
                                .response();

                String refreshToken = loginResponse.getCookie("refresh_token");

                getTestFixture().getUserFactory().deleteById(user.getId());

                spec().withCsrf()
                                .build()
                                .cookie("refresh_token", refreshToken)
                                .when().post("/auth/refresh")
                                .then()
                                .statusCode(401);
        }
}
