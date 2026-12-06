package com.deli.backend.user;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.Mailpit;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

class PostUsersIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/users";

    private final UserRepository userRepository;

    @Autowired
    public PostUsersIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            UserRepository userRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.userRepository = userRepository;
    }

    @BeforeEach
    void clearMail() {
        Mailpit.clear();
    }

    private User create(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    private static Map<String, Object> invite(String email, String role) {
        return Map.of("name", "  New   Person ", "email", email, "role", role);
    }

    @Nested
    class WithAdminJwt {

        @Test
        void editor_returns201_pendingInvite_andEmailsAWelcomeLink() {
            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .body(invite(" New.Person@Deli.Test ", "EDITOR"))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(201)
                    .body(matchesJsonSchemaInClasspath("schemas/user.json"))
                    .body("email", equalTo("new.person@deli.test"))
                    .body("name", equalTo("New Person"))
                    .body("role", equalTo("EDITOR"))
                    .body("active", equalTo(true))
                    .body("invitePending", equalTo(true));

            assertThat(Mailpit.latestRecipient()).isEqualTo("new.person@deli.test");
            assertThat(Mailpit.latestSubject()).isEqualTo("You've been invited to Deli CRM");
        }

        @Test
        void withARecoveryEmail_storesItUnconfirmed_andEmailsEachAddressItsLink() {
            Map<String, Object> body = new java.util.HashMap<>(invite("sam@deli.test", "EDITOR"));
            body.put("recoveryEmail", " Sam.Home@Example.ORG ");

            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .body(body)
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(201)
                    .body(matchesJsonSchemaInClasspath("schemas/user.json"))
                    .body("recoveryEmail", equalTo("sam.home@example.org"))
                    .body("recoveryEmailVerified", equalTo(false));

            assertThat(userRepository.findByEmail("sam@deli.test").orElseThrow().getRecoveryEmail())
                    .isEqualTo("sam.home@example.org");
            // the invite to the sign-in email; the confirmation to the recovery email
            assertThat(Mailpit.latestSubjectTo("sam@deli.test")).isEqualTo("You've been invited to Deli CRM");
            assertThat(Mailpit.latestSubjectTo("sam.home@example.org"))
                    .isEqualTo("Confirm your recovery email for Deli CRM");
            assertThat(Mailpit.count()).isEqualTo(2);
        }

        @Test
        void withoutARecoveryEmail_hasNone() {
            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .body(invite("solo@deli.test", "EDITOR"))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(201)
                    .body("recoveryEmail", equalTo(null))
                    .body("recoveryEmailVerified", equalTo(false));
            assertThat(Mailpit.count()).isEqualTo(1); // just the invite
        }

        @Test
        void invalidOrSameRecoveryEmail_returns400OnRecoveryEmail_andCreatesNothing() {
            User admin = create(Role.ADMIN);
            for (String recovery : new String[] { "not-an-email", "SAME@deli.test" }) {
                Map<String, Object> body = new java.util.HashMap<>(invite("same@deli.test", "EDITOR"));
                body.put("recoveryEmail", recovery);

                spec().withJwt(admin).withCsrf().build()
                        .body(body)
                        .when().post(ENDPOINT)
                        .then()
                        .statusCode(400)
                        .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                        .body("errors", hasKey("recoveryEmail"));
            }

            assertThat(userRepository.findByEmail("same@deli.test")).isEmpty();
            assertThat(Mailpit.count()).isZero();
        }

        @Test
        void theInviteLink_setsThePassword_andThenTheyCanSignIn() {
            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .body(invite("joiner@deli.test", "EDITOR"))
                    .when().post(ENDPOINT)
                    .then().statusCode(201);

            spec().withCsrf().build()
                    .body(Map.of("token", Mailpit.latestResetToken(), "newPassword", "Joiner-pass-123!"))
                    .when().post("/auth/reset-password")
                    .then().statusCode(200);

            assertThat(userRepository.findByEmail("joiner@deli.test").orElseThrow().isInvitePending()).isFalse();
            spec().build()
                    .body(Map.of("email", "joiner@deli.test", "password", "Joiner-pass-123!"))
                    .when().post("/auth/login")
                    .then().statusCode(200).body("status", equalTo("SIGNED_IN"));
        }

        @Test
        void admin_returns403_andCreatesNothing() {
            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .body(invite("boss@deli.test", "ADMIN"))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/access-denied"))
                    .body("detail", equalTo("Only the maintainer can give or remove the admin role"));

            assertThat(userRepository.findByEmail("boss@deli.test")).isEmpty();
            assertThat(Mailpit.count()).isZero();
        }

        @Test
        void takenEmail_ignoringCase_returns409() {
            User existing = create(Role.EDITOR);

            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .body(invite(existing.getEmail().toUpperCase(), "EDITOR"))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(409)
                    .body("type", endsWith("/problems/conflict"));
        }

        @Test
        void invalidBody_returns400OnEachField() {
            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .body(Map.of("name", " ", "email", "not-an-email", "role", "OWNER"))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("name"))
                    .body("errors", hasKey("email"))
                    .body("errors", hasKey("role"));
        }

        @Test
        void withoutCsrf_returns403() {
            spec().withJwt(create(Role.ADMIN)).build()
                    .body(invite("x@deli.test", "EDITOR"))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body("type", endsWith("/problems/csrf-token-invalid"));
        }
    }

    @Nested
    class WithMaintainerJwt {

        @Test
        void admin_returns201() {
            spec().withJwt(create(Role.MAINTAINER)).withCsrf().build()
                    .body(invite("owner@deli.test", "ADMIN"))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(201)
                    .body("role", equalTo("ADMIN"));
        }

        @Test
        void maintainer_returns403() {
            spec().withJwt(create(Role.MAINTAINER)).withCsrf().build()
                    .body(invite("second@deli.test", "MAINTAINER"))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body("detail", equalTo("The maintainer role can't be given to anyone"));
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void returns403() {
            spec().withJwt(create(Role.EDITOR)).withCsrf().build()
                    .body(invite("x@deli.test", "EDITOR"))
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body("type", endsWith("/problems/access-denied"));
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(create(Role.ADMIN)).withCsrf().build()
                    .body(invite("x@deli.test", "EDITOR"))
                    .when().post(ENDPOINT)
                    .then().statusCode(401);
        }
    }

    @Nested
    class WithInvalidJwt {

        @Test
        void returns401() {
            spec().withInvalidJwt().withCsrf().build()
                    .body(invite("x@deli.test", "EDITOR"))
                    .when().post(ENDPOINT)
                    .then().statusCode(401);
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().withCsrf().build()
                    .body(invite("x@deli.test", "EDITOR"))
                    .when().post(ENDPOINT)
                    .then().statusCode(401);
        }
    }
}
