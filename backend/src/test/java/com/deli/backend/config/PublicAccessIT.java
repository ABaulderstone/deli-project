package com.deli.backend.config;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.hamcrest.Matchers.endsWith;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;

import io.restassured.http.Method;

/**
 * {@code /public/**} is anonymous and world-readable, but only for {@code GET}. Any other method
 * falls through to deny-by-default, so a write endpoint added under {@code /public} can never become
 * anonymous by accident.
 *
 * <p>These tests use a path with no handler, so they test the access rule rather than an endpoint
 * ({@code GetPublicCatalogIT} covers {@code /public/catalog}). A request allowed through security reaches routing and gets <b>404</b>. A
 * request blocked by security gets <b>401</b> before routing. The writes carry a valid CSRF token,
 * because the CSRF filter runs before authorization: without one they'd get 403 from CSRF whatever
 * the access rule says, and the test would prove nothing.
 */
class PublicAccessIT extends IntegrationTestSuite {

    private static final String PUBLIC_PATH = "/public/anything";

    @Autowired
    public PublicAccessIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @Test
    void anonymousGet_isAllowedThroughSecurity() {
        spec()
                .build()
                .when().get(PUBLIC_PATH)
                .then()
                .statusCode(404) // reached routing: nothing is mapped at this path
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/not-found"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "POST", "PUT", "PATCH", "DELETE" })
    void anonymousWrite_isRejectedBeforeRouting(String method) {
        spec().withCsrf()
                .build()
                .body("{}")
                .when().request(Method.valueOf(method), PUBLIC_PATH)
                .then()
                .statusCode(401)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/authentication-required"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "POST", "PUT", "PATCH", "DELETE" })
    void nonStaffWrite_isForbidden(String method) {
        spec().withJwtForRole("SITE_BUILD").withCsrf()
                .build()
                .body("{}")
                .when().request(Method.valueOf(method), PUBLIC_PATH)
                .then()
                .statusCode(403)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/access-denied"));
    }
}
