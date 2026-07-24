package com.deli.backend.auth;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.common.E2ETestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.config.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

class AuthE2ETest extends E2ETestSuite {

    @Autowired
    public AuthE2ETest(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @Test
    void loginWithValidCredentials_returnsOkAndSetsCookies() {
        UserFactoryOptions options = new UserFactoryOptions();
        options.setRawPassword("Password1!");
        User user = getTestFixture().getUserFactory()
                .create(options);

        spec()
                .build()
                .body(Map.of("email", user.getEmail(), "password", "Password1!"))
                .when().post("/auth/login")
                .then()
                .statusCode(200)
                .cookie("access_token", notNullValue())
                .cookie("refresh_token", notNullValue());
    }

    @Test
    void loginWithWrongPassword_returns401WithGenericMessage() {
        UserFactoryOptions options = new UserFactoryOptions();
        options.setRawPassword("Password1!");
        User user = getTestFixture().getUserFactory()
                .create(options);

        spec()
                .build()
                .body(Map.of("email", user.getEmail(), "password", "wrong-password"))
                .when().post("/auth/login")
                .then()
                .statusCode(401)
                .body("message", equalTo("Invalid email or password"));
    }

}
