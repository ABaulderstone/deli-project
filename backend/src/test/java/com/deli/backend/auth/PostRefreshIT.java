package com.deli.backend.auth;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

import io.restassured.response.Response;

class PostRefreshIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/auth/refresh";
    private static final String PASSWORD = "Password123!";

    @Autowired
    public PostRefreshIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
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

        @Test
        void returns401AndRevokesAllSessions() {
            String originalRefreshToken = login(createUser()).getCookie("refresh_token");

            // first use — rotates successfully
            String rotatedRefreshToken = refresh(originalRefreshToken)
                    .then()
                    .statusCode(200)
                    .extract()
                    .cookie("refresh_token");

            // reuse the ORIGINAL (now-revoked) token — should be detected as reuse
            refresh(originalRefreshToken).then().statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            // reuse detection revokes ALL sessions for the user, including the rotated one
            refresh(rotatedRefreshToken).then().statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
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
