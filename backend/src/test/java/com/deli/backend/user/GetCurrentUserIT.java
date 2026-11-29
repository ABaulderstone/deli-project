package com.deli.backend.user;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.user.entities.User;

class GetCurrentUserIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/users/current";

    @Autowired
    public GetCurrentUserIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @Nested
    class WithValidJwt {

        @Test
        void returns200() {
            User user = getTestFixture().getUserFactory().create();

            spec().withJwt(user)
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/user.json"));
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            User user = getTestFixture().getUserFactory().create();

            spec().withExpiredJwt(user)
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithInvalidJwt {

        @Test
        void returns401() {
            spec().withInvalidJwt()
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec()
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .contentType("application/problem+json")
                    .body("type", endsWith("/problems/authentication-required"))
                    .body("title", equalTo("Authentication required"))
                    .body("instance", equalTo(ENDPOINT));
        }
    }
}
