package com.deli.backend.auth;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import static org.hamcrest.Matchers.equalTo;
import static io.restassured.RestAssured.given;

import com.deli.backend.common.E2ETestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.user.entities.User;

class PasswordResetE2ETest extends E2ETestSuite {

    @Autowired
    public PasswordResetE2ETest(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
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

    // @Test
    // void resetPassword_withValidToken_updatesPasswordAndRevokesTokens() {
    // // this test needs the raw token, which never reaches an HTTP response —
    // // so grab it via the service/repository directly rather than parsing the
    // email
    // // body
    // }
}