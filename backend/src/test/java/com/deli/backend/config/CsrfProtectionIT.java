package com.deli.backend.config;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

/**
 * CSRF failures get their own problem type ({@code csrf-token-invalid}), distinct from a real
 * permission denial ({@code access-denied}). The CRM re-fetches the token and retries once on the
 * former, and must never retry the latter. These tests pin that difference.
 */
class CsrfProtectionIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/categories";

    @Autowired
    public CsrfProtectionIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User createAdmin() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build());
    }

    @Test
    void missingToken_returns403CsrfTokenInvalid() {
        spec().withJwt(createAdmin())
                .build()
                .body(Map.of("name", "Dairy"))
                .when().post(ENDPOINT)
                .then()
                .statusCode(403)
                .contentType("application/problem+json")
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/csrf-token-invalid"));

        assertThat(getTestFixture().getCategoryFactory().repoEmpty()).isTrue();
    }

    @Test
    void headerNotMatchingCookie_returns403CsrfTokenInvalid() {
        spec().withJwt(createAdmin())
                .build()
                .cookie("XSRF-TOKEN", "the-cookie-value")
                .header("X-XSRF-TOKEN", "a-different-value")
                .body(Map.of("name", "Dairy"))
                .when().post(ENDPOINT)
                .then()
                .statusCode(403)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/csrf-token-invalid"));

        assertThat(getTestFixture().getCategoryFactory().repoEmpty()).isTrue();
    }

    @Test
    void validTokenButNoPermission_returns403AccessDenied() {
        // CSRF passes, authorization fails: must NOT look like a CSRF problem, or a client would retry it
        spec().withJwtForRole("SITE_BUILD").withCsrf()
                .build()
                .body(Map.of("name", "Dairy"))
                .when().post(ENDPOINT)
                .then()
                .statusCode(403)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/access-denied"));
    }
}
