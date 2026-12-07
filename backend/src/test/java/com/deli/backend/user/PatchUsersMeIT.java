package com.deli.backend.user;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;

import java.util.Map;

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

class PatchUsersMeIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/users/me";

    private final UserRepository users;

    @Autowired
    public PatchUsersMeIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            UserRepository users) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.users = users;
    }

    private User editor() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.EDITOR).build());
    }

    @Nested
    class WithEditorJwt {

        @Test
        void validName_returns200AndSavesIt() {
            User editor = editor();

            spec().withJwt(editor).withCsrf()
                    .build()
                    .body(Map.of("name", "  Sam   Smith "))
                    .when().patch(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/user.json"))
                    .body("id", equalTo(editor.getId().toString()))
                    .body("name", equalTo("Sam Smith"));

            assertThat(users.findById(editor.getId()).orElseThrow().getName()).isEqualTo("Sam Smith");
        }

        @Test
        void otherFields_areIgnored() {
            User editor = editor();

            spec().withJwt(editor).withCsrf()
                    .build()
                    .body(Map.of("name", "Sam", "role", "ADMIN", "email", "taken-over@evil.test", "active", false))
                    .when().patch(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("role", equalTo("EDITOR"))
                    .body("email", equalTo(editor.getEmail()))
                    .body("active", equalTo(true));
        }

        @Test
        void blankName_returns400OnName() {
            spec().withJwt(editor()).withCsrf()
                    .build()
                    .body(Map.of("name", "   "))
                    .when().patch(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("name"));
        }

        @Test
        void deactivatedAccount_returns403() {
            User deactivated = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().active(false).build());

            spec().withJwt(deactivated).withCsrf()
                    .build()
                    .body(Map.of("name", "Still here"))
                    .when().patch(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/access-denied"));
        }

        @Test
        void withoutCsrf_returns403CsrfTokenInvalid() {
            spec().withJwt(editor())
                    .build()
                    .body(Map.of("name", "Sam"))
                    .when().patch(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));
        }
    }

    @Nested
    class WithMaintainerJwt {

        @Test
        void renamesThemselvesToo() {
            User maintainer = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().role(Role.MAINTAINER).build());

            spec().withJwt(maintainer).withCsrf()
                    .build()
                    .body(Map.of("name", "Support"))
                    .when().patch(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("name", equalTo("Support"));
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(editor()).withCsrf()
                    .build()
                    .body(Map.of("name", "Sam"))
                    .when().patch(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithInvalidJwt {

        @Test
        void returns401() {
            spec().withInvalidJwt().withCsrf()
                    .build()
                    .body(Map.of("name", "Sam"))
                    .when().patch(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().withCsrf()
                    .build()
                    .body(Map.of("name", "Sam"))
                    .when().patch(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
