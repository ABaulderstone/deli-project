package com.deli.backend.auth;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import static org.hamcrest.Matchers.equalTo;
import static io.restassured.RestAssured.given;

import com.deli.backend.common.E2ETestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.config.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

class PasswordResetE2ETest extends E2ETestSuite {

        @Autowired
        public PasswordResetE2ETest(TestFixture testFixture, JwtService jwtService,
                        CsrfTokenRepository csrfTokenRepository) {
                super(testFixture, jwtService, csrfTokenRepository);
        }

        @AfterEach
        void clearMailpit() {
                given().baseUri("http://localhost:8025").when().delete("/api/v1/messages");
        }

        @Test
        void forgotPassword_existingUser_sendsEmailAndReturns200() {
                User user = getTestFixture().getUserFactory().create();

                spec().withCsrf()
                                .build()
                                .body(Map.of("email", user.getEmail(), "useRecoveryEmail", false))
                                .when().post("/auth/forgot-password")
                                .then()
                                .statusCode(200);

                // confirm Mailpit actually received it
                given()
                                .baseUri("http://localhost:8025")
                                .when().get("/api/v1/messages")
                                .then()
                                .statusCode(200)
                                .body("messages[0].To[0].Address", equalTo(user.getEmail()));
        }

        @Test
        void forgotPassword_nonexistentUser_stillReturns200() {
                spec().withCsrf()
                                .build()
                                .body(Map.of("email", "nobody@nowhere.com", "useRecoveryEmail", false))
                                .when().post("/auth/forgot-password")
                                .then()
                                .statusCode(200); // no enumeration — same response either way
        }

        @Test
        void resetPassword_withValidToken_updatesPasswordAndRevokesTokens() {
                UserFactoryOptions options = new UserFactoryOptions();
                options.setRawPassword("OldPassword123!");
                User user = getTestFixture().getUserFactory().create(options);

                spec().withCsrf()
                                .build()
                                .body(Map.of("email", user.getEmail(), "useRecoveryEmail", false))
                                .when().post("/auth/forgot-password")
                                .then()
                                .statusCode(200);

                String token = getLatestResetToken();

                spec().withCsrf()
                                .build()
                                .body(Map.of("token", token, "newPassword", "NewPassword123!"))
                                .when().post("/auth/reset-password")
                                .then()
                                .statusCode(200);

                // confirm new password actually works
                spec().withCsrf()
                                .build()
                                .body(Map.of("email", user.getEmail(), "password", "NewPassword123!"))
                                .when().post("/auth/login")
                                .then()
                                .statusCode(200);

                // confirm old password no longer works
                spec().withCsrf()
                                .build()
                                .body(Map.of("email", user.getEmail(), "password", "OldPassword123!"))
                                .when().post("/auth/login")
                                .then()
                                .statusCode(401);
        }

        @Test
        void resetPassword_reusedToken_returns401() {

                UserFactoryOptions options = new UserFactoryOptions();
                options.setRawPassword("OldPassword123!");
                User user = getTestFixture().getUserFactory().create(options);

                spec().withCsrf()
                                .build()
                                .body(Map.of("email", user.getEmail(), "useRecoveryEmail", false))
                                .when().post("/auth/forgot-password")
                                .then()
                                .statusCode(200);

                String token = getLatestResetToken();

                // first use — succeeds
                spec().withCsrf()
                                .build()
                                .body(Map.of("token", token, "newPassword", "NewPassword123!"))
                                .when().post("/auth/reset-password")
                                .then()
                                .statusCode(200);

                // second use of same token — should fail
                spec().withCsrf()
                                .build()
                                .body(Map.of("token", token, "newPassword", "AnotherPassword123!"))
                                .when().post("/auth/reset-password")
                                .then()
                                .statusCode(401);
        }

        protected String getLatestResetToken() {
                String messageId = given()
                                .baseUri("http://localhost:8025")
                                .when().get("/api/v1/messages")
                                .then()
                                .extract()
                                .path("messages[0].ID");

                String emailBody = given()
                                .baseUri("http://localhost:8025")
                                .when().get("/api/v1/message/" + messageId)
                                .then()
                                .extract()
                                .path("Text");

                return extractToken(emailBody);
        }

        private String extractToken(String emailBody) {
                Matcher matcher = Pattern.compile("token=([\\w-]+)").matcher(emailBody);
                if (!matcher.find()) {
                        throw new IllegalStateException("No token found in email body: " + emailBody);
                }
                return matcher.group(1);
        }
}