package com.deli.backend.auth;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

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
                    .cookie("access_token", notNullValue())
                    .cookie("refresh_token", notNullValue());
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
}
