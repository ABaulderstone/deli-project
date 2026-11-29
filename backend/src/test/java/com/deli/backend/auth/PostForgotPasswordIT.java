package com.deli.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.Mailpit;
import com.deli.backend.common.TestFixture;
import com.deli.backend.user.entities.User;

class PostForgotPasswordIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/auth/forgot-password";

    @Autowired
    public PostForgotPasswordIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @AfterEach
    void clearMailpit() {
        Mailpit.clear();
    }

    @Nested
    class ForExistingUser {

        @Test
        void sendsResetEmailAndReturns200() {
            User user = getTestFixture().getUserFactory().create();

            spec().withCsrf()
                    .build()
                    .body(Map.of("email", user.getEmail(), "useRecoveryEmail", false))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(200);

            assertThat(Mailpit.latestRecipient()).isEqualTo(user.getEmail());
        }
    }

    @Nested
    class ForNonexistentUser {

        @Test
        void stillReturns200() {
            spec().withCsrf()
                    .build()
                    .body(Map.of("email", "nobody@nowhere.com", "useRecoveryEmail", false))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(200); // no enumeration — same response either way
        }
    }
}
