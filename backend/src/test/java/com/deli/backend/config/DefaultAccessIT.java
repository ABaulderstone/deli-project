package com.deli.backend.config;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.product.entities.Category;

/**
 * Staff endpoints are deny-by-default: a principal that is authenticated but doesn't hold a staff
 * role (ADMIN/EDITOR) gets 403 everywhere that isn't explicitly opened up.
 *
 * <p>No such principal exists yet. The planned site-build credential ({@code ROLE_SITE_BUILD}) will
 * be the first. Until then a validly signed JWT with a made-up role stands in for it. With the old
 * {@code anyRequest().authenticated()} rule, these requests got 200s, and a 500 on
 * {@code /users/current}, which assumes the principal is a real user.
 */
class DefaultAccessIT extends IntegrationTestSuite {

    private static final String NON_STAFF_ROLE = "SITE_BUILD";

    @Autowired
    public DefaultAccessIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @Test
    void nonStaffPrincipal_listCategories_returns403() {
        spec().withJwtForRole(NON_STAFF_ROLE)
                .build()
                .when().get("/categories")
                .then()
                .statusCode(403)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/access-denied"));
    }

    @Test
    void nonStaffPrincipal_getCategory_returns403() {
        Category category = getTestFixture().getCategoryFactory().create();

        spec().withJwtForRole(NON_STAFF_ROLE)
                .build()
                .when().get("/categories/{id}", category.getId())
                .then()
                .statusCode(403)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/access-denied"));
    }

    @Test
    void nonStaffPrincipal_currentUser_returns403NotServerError() {
        spec().withJwtForRole(NON_STAFF_ROLE)
                .build()
                .when().get("/users/current")
                .then()
                .statusCode(403)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/access-denied"));
    }

    @Test
    void nonStaffPrincipal_createCategory_returns403AndCreatesNothing() {
        spec().withJwtForRole(NON_STAFF_ROLE).withCsrf()
                .build()
                .body(Map.of("name", "Dairy"))
                .when().post("/categories")
                .then()
                .statusCode(403)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/access-denied"));

        assertThat(getTestFixture().getCategoryFactory().repoEmpty()).isTrue();
    }

    @Test
    void nonStaffPrincipal_unknownPath_returns403NotLeaking404() {
        // denied before routing, so callers without a staff role can't probe which paths exist
        spec().withJwtForRole(NON_STAFF_ROLE)
                .build()
                .when().get("/does-not-exist")
                .then()
                .statusCode(403)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
    }
}
