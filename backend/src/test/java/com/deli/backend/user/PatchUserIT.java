package com.deli.backend.user;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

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

import io.restassured.response.Response;

class PatchUserIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/users/{id}";
    private static final String PASSWORD = "Password1!";

    private final UserRepository userRepository;

    @Autowired
    public PatchUserIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            UserRepository userRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.userRepository = userRepository;
    }

    private User create(Role role) {
        return getTestFixture().getUserFactory()
                .create(UserFactoryOptions.builder().role(role).rawPassword(PASSWORD).build());
    }

    private User reload(User user) {
        return userRepository.findById(user.getId()).orElseThrow();
    }

    private Response patch(User actor, User target, Map<String, Object> body) {
        return spec().withJwt(actor).withCsrf().build()
                .body(body)
                .when().patch(ENDPOINT, target.getId());
    }

    private static Map<String, Object> body(Object... pairs) {
        Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }

    @Nested
    class WithAdminJwt {

        @Test
        void renamesAndChangesTheEmailOfAnEditor() {
            User editor = create(Role.EDITOR);

            patch(create(Role.ADMIN), editor, body("name", " Sam  Smith ", "email", "Sam@Deli.Test"))
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/user.json"))
                    .body("name", equalTo("Sam Smith"))
                    .body("email", equalTo("sam@deli.test"));
        }

        @Test
        void deactivatingAnEditor_endsTheirSessions_andBlocksSignIn() {
            User editor = create(Role.EDITOR);
            String refreshToken = spec().build()
                    .body(Map.of("email", editor.getEmail(), "password", PASSWORD))
                    .when().post("/auth/login")
                    .then().statusCode(200)
                    .extract().cookie("refresh_token");

            patch(create(Role.ADMIN), editor, body("active", false))
                    .then().statusCode(200).body("active", equalTo(false));

            spec().build().cookie("refresh_token", refreshToken)
                    .when().post("/auth/refresh")
                    .then().statusCode(401);
            spec().build()
                    .body(Map.of("email", editor.getEmail(), "password", PASSWORD))
                    .when().post("/auth/login")
                    .then().statusCode(401);
        }

        @Test
        void reactivatingAnEditor_works() {
            User editor = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().active(false).build());

            patch(create(Role.ADMIN), editor, body("active", true))
                    .then().statusCode(200).body("active", equalTo(true));
        }

        @Test
        void deactivatingYourself_returns409() {
            User admin = create(Role.ADMIN);

            patch(admin, admin, body("active", false))
                    .then()
                    .statusCode(409)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/conflict"));
            assertThat(reload(admin).isActive()).isTrue();
        }

        @Test
        void changingAnotherAdmin_returns403() {
            User other = create(Role.ADMIN);

            patch(create(Role.ADMIN), other, body("active", false))
                    .then()
                    .statusCode(403)
                    .body("type", endsWith("/problems/access-denied"));
            assertThat(reload(other).isActive()).isTrue();
        }

        @Test
        void promotingAnEditorToAdmin_returns403() {
            User editor = create(Role.EDITOR);

            patch(create(Role.ADMIN), editor, body("role", "ADMIN"))
                    .then().statusCode(403);
            assertThat(reload(editor).getRole()).isEqualTo(Role.EDITOR);
        }

        @Test
        void setsAndClearsTheRecoveryEmailOfAnEditor() {
            User admin = create(Role.ADMIN);
            User editor = create(Role.EDITOR);

            patch(admin, editor, body("recoveryEmail", " Home@Example.org "))
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/user.json"))
                    .body("recoveryEmail", equalTo("home@example.org"))
                    .body("recoveryEmailVerified", equalTo(false));
            assertThat(Mailpit.latestSubjectTo("home@example.org"))
                    .isEqualTo("Confirm your recovery email for Deli CRM");

            // other fields alone leave it as it is; blank clears it
            patch(admin, editor, body("name", "Renamed")).then().statusCode(200)
                    .body("recoveryEmail", equalTo("home@example.org"));
            patch(admin, editor, body("recoveryEmail", "")).then().statusCode(200)
                    .body("recoveryEmail", equalTo(null));
            assertThat(reload(editor).getRecoveryEmail()).isNull();
        }

        @Test
        void changingAConfirmedRecoveryEmail_unconfirmsIt_andEmailsTheNewAddress() {
            User editor = getTestFixture().getUserFactory().create(UserFactoryOptions.builder()
                    .recoveryEmail("old@home.example").recoveryEmailVerified(true).build());
            Mailpit.clear();

            patch(create(Role.ADMIN), editor, body("recoveryEmail", "new@home.example"))
                    .then().statusCode(200).body("recoveryEmailVerified", equalTo(false));

            assertThat(Mailpit.countTo("new@home.example")).isEqualTo(1);
            assertThat(Mailpit.countTo("old@home.example")).isZero();
        }

        @Test
        void otherChanges_keepAConfirmedRecoveryEmailConfirmed() {
            User editor = getTestFixture().getUserFactory().create(UserFactoryOptions.builder()
                    .recoveryEmail("kept@home.example").recoveryEmailVerified(true).build());
            Mailpit.clear();

            patch(create(Role.ADMIN), editor, body("name", "Renamed", "recoveryEmail", "KEPT@home.example"))
                    .then().statusCode(200).body("recoveryEmailVerified", equalTo(true));
            assertThat(Mailpit.count()).isZero();
        }

        @Test
        void recoveryEmailSameAsTheEmail_returns400OnRecoveryEmail() {
            User editor = create(Role.EDITOR);

            patch(create(Role.ADMIN), editor, body("recoveryEmail", editor.getEmail().toUpperCase()))
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("recoveryEmail"));
            assertThat(reload(editor).getRecoveryEmail()).isEqualTo(editor.getRecoveryEmail());
        }

        @Test
        void theSupportAccountsRecoveryEmail_returns403() {
            patch(create(Role.ADMIN), create(Role.MAINTAINER), body("recoveryEmail", "home@example.org"))
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }

        @Test
        void theSupportAccount_canBeDeactivated_butNotEdited() {
            User admin = create(Role.ADMIN);
            User maintainer = create(Role.MAINTAINER);

            patch(admin, maintainer, body("name", "Not support")).then().statusCode(403);
            patch(admin, maintainer, body("active", false)).then().statusCode(200);

            assertThat(reload(maintainer).isActive()).isFalse();
            assertThat(reload(maintainer).getName()).isEqualTo(maintainer.getName());
        }

        @Test
        void takenEmail_returns409() {
            User other = create(Role.EDITOR);

            patch(create(Role.ADMIN), create(Role.EDITOR), body("email", other.getEmail().toUpperCase()))
                    .then().statusCode(409);
        }

        @Test
        void invalidBody_returns400() {
            patch(create(Role.ADMIN), create(Role.EDITOR), body("name", " ", "email", "nope", "role", "OWNER"))
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("name"))
                    .body("errors", hasKey("email"))
                    .body("errors", hasKey("role"));
        }

        @Test
        void unknownUser_returns404() {
            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .body(body("name", "X"))
                    .when().patch(ENDPOINT, UUID.randomUUID())
                    .then().statusCode(404).body("type", endsWith("/problems/not-found"));
        }

        @Test
        void withoutCsrf_returns403() {
            spec().withJwt(create(Role.ADMIN)).build()
                    .body(body("name", "X"))
                    .when().patch(ENDPOINT, create(Role.EDITOR).getId())
                    .then().statusCode(403).body("type", endsWith("/problems/csrf-token-invalid"));
        }
    }

    @Nested
    class WithMaintainerJwt {

        @Test
        void promotesAnEditorToAdmin() {
            User editor = create(Role.EDITOR);

            patch(create(Role.MAINTAINER), editor, body("role", "ADMIN"))
                    .then().statusCode(200).body("role", equalTo("ADMIN"));
        }

        @Test
        void demotingTheLastActiveAdmin_returns409() {
            User onlyAdmin = create(Role.ADMIN);

            patch(create(Role.MAINTAINER), onlyAdmin, body("role", "EDITOR"))
                    .then()
                    .statusCode(409)
                    .body("detail", equalTo(
                            "This is the only active admin. Make someone else an admin before changing this account."));
            assertThat(reload(onlyAdmin).getRole()).isEqualTo(Role.ADMIN);
        }

        @Test
        void deactivatingOneOfTwoAdmins_works() {
            User admin = create(Role.ADMIN);
            create(Role.ADMIN);

            patch(create(Role.MAINTAINER), admin, body("active", false))
                    .then().statusCode(200);
        }

        @Test
        void makingSomeoneAMaintainer_returns403() {
            patch(create(Role.MAINTAINER), create(Role.EDITOR), body("role", "MAINTAINER"))
                    .then().statusCode(403);
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void returns403() {
            patch(create(Role.EDITOR), create(Role.EDITOR), body("name", "X"))
                    .then().statusCode(403).body("type", endsWith("/problems/access-denied"));
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(create(Role.ADMIN)).withCsrf().build()
                    .body(body("name", "X"))
                    .when().patch(ENDPOINT, create(Role.EDITOR).getId())
                    .then().statusCode(401);
        }
    }

    @Nested
    class WithInvalidJwt {

        @Test
        void returns401() {
            spec().withInvalidJwt().withCsrf().build()
                    .body(body("name", "X"))
                    .when().patch(ENDPOINT, create(Role.EDITOR).getId())
                    .then().statusCode(401);
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().withCsrf().build()
                    .body(body("name", "X"))
                    .when().patch(ENDPOINT, create(Role.EDITOR).getId())
                    .then().statusCode(401);
        }
    }
}
