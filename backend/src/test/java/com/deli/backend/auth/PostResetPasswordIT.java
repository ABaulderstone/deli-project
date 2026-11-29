package com.deli.backend.auth;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.Mailpit;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

import io.restassured.response.ValidatableResponse;

class PostResetPasswordIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/auth/reset-password";
    private static final String OLD_PASSWORD = "OldPassword123!";
    private static final String NEW_PASSWORD = "NewPassword123!";

    @Autowired
    public PostResetPasswordIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @AfterEach
    void clearMailpit() {
        Mailpit.clear();
    }

    private User createUser() {
        return getTestFixture().getUserFactory()
                .create(UserFactoryOptions.builder().rawPassword(OLD_PASSWORD).build());
    }

    /** Triggers the forgot-password flow and returns the token from the emailed link. */
    private String requestResetToken(User user) {
        spec().withCsrf()
                .build()
                .body(Map.of("email", user.getEmail(), "useRecoveryEmail", false))
                .when().post("/auth/forgot-password")
                .then()
                .statusCode(200);

        return Mailpit.latestResetToken();
    }

    private ValidatableResponse resetPassword(String token, String newPassword) {
        return spec().withCsrf()
                .build()
                .body(Map.of("token", token, "newPassword", newPassword))
                .when().post(ENDPOINT)
                .then();
    }

    private ValidatableResponse login(User user, String password) {
        return spec().withCsrf()
                .build()
                .body(Map.of("email", user.getEmail(), "password", password))
                .when().post("/auth/login")
                .then();
    }

    @Nested
    class WithValidToken {

        @Test
        void updatesPasswordAndReturns200() {
            User user = createUser();
            String token = requestResetToken(user);

            resetPassword(token, NEW_PASSWORD).statusCode(200);

            login(user, NEW_PASSWORD).statusCode(200);
            login(user, OLD_PASSWORD).statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithUsedToken {

        @Test
        void returns401() {
            User user = createUser();
            String token = requestResetToken(user);

            resetPassword(token, NEW_PASSWORD).statusCode(200);

            resetPassword(token, "AnotherPassword123!").statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
