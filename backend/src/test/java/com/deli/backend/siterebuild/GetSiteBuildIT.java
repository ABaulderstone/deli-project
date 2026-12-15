package com.deli.backend.siterebuild;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

/**
 * The test profile has publishing off, as dev does, so this covers that shape and the auth rules.
 * The GitHub-backed status is in {@code SiteRebuildIT} and {@code SiteBuildStatusTest}.
 */
class GetSiteBuildIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/site/build";

    @Autowired
    public GetSiteBuildIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User user(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    @Nested
    class WithValidJwt {
        @ParameterizedTest
        @EnumSource(Role.class)
        void publishingNotSetUp_saysSoForEveryStaffRole(Role role) {
            spec().withJwt(user(role))
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/site-build.json"))
                    .body("enabled", equalTo(false))
                    .body("state", equalTo("IDLE"))
                    .body("lastPublishedAt", nullValue())
                    .body("lastRequestedAt", nullValue())
                    .body("publishesAt", nullValue());
        }
    }

    @Nested
    class WithoutJwt {
        @Test
        void returns401() {
            spec().build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithExpiredJwt {
        @Test
        void returns401() {
            spec().withExpiredJwt(user(Role.EDITOR))
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
