package com.deli.backend.siterebuild;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;

import org.junit.jupiter.api.Nested;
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
 * "Publish changes now" with publishing off (the test profile): a 409 explaining why, and the auth
 * and CSRF rules. A real dispatch is covered by {@code SiteRebuildIT}.
 */
class PostSiteBuildIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/site/build";

    @Autowired
    public PostSiteBuildIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User user(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    @Nested
    class WithEditorJwt {
        @Test
        void publishingNotSetUp_returns409() {
            spec().withJwt(user(Role.EDITOR)).withCsrf()
                    .build()
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(409)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/conflict"))
                    .body("detail", equalTo("Publishing the website isn't set up in this environment"));
        }

        @Test
        void withoutCsrf_returns403CsrfTokenInvalid() {
            spec().withJwt(user(Role.EDITOR))
                    .build()
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));
        }
    }

    @Nested
    class WithAdminJwt {
        @Test
        void publishingNotSetUp_returns409() {
            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(409)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {
        @Test
        void returns401() {
            spec().withCsrf()
                    .build()
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
