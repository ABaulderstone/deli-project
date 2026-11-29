package com.deli.backend.user;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.user.entities.User;

public class UserIT extends IntegrationTestSuite {

    @Autowired
    public UserIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);

    }

    @Test
    void accessCurrentUserWithValidCredentials_returnsOkAndUser() {
        User user = this.getTestFixture().getUserFactory().create();
        spec()
                .withJwt(user)
                .build().when().get("/users/current")
                .then()
                .statusCode(200);
    }

    @Test
    void protectedEndpoint_withoutJwt_returns401() {
        spec()
                .build()
                .when().get("/users/current")
                .then()
                .statusCode(401);
    }

}
