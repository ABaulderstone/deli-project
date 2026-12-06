package com.deli.backend.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.endsWith;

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

class PostUserPasswordResetIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/users/{id}/password-reset";

    @Autowired
    public PostUserPasswordResetIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @BeforeEach
    void clearMail() {
        Mailpit.clear();
    }

    private User create(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    @Nested
    class WithAdminJwt {

        @Test
        void anEditor_returns204_andEmailsThemAResetLink() {
            User editor = create(Role.EDITOR);

            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .when().post(ENDPOINT, editor.getId())
                    .then().statusCode(204).body(emptyString());

            assertThat(Mailpit.latestRecipient()).isEqualTo(editor.getEmail());
            assertThat(Mailpit.latestSubject()).isEqualTo("Reset your password");
        }

        @Test
        void anotherAdmin_returns403() {
            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .when().post(ENDPOINT, create(Role.ADMIN).getId())
                    .then().statusCode(403).body("type", endsWith("/problems/access-denied"));
            assertThat(Mailpit.count()).isZero();
        }

        @Test
        void aPendingInvite_returns409() {
            User invited = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().invitePending(true).build());

            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .when().post(ENDPOINT, invited.getId())
                    .then().statusCode(409).body("detail", endsWith("Resend the invite instead."));
        }

        @Test
        void aDeactivatedEditor_returns409() {
            User inactive = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().active(false).build());

            spec().withJwt(create(Role.ADMIN)).withCsrf().build()
                    .when().post(ENDPOINT, inactive.getId())
                    .then().statusCode(409);
        }
    }

    @Nested
    class WithMaintainerJwt {

        @Test
        void anAdmin_returns204() {
            User admin = create(Role.ADMIN);

            spec().withJwt(create(Role.MAINTAINER)).withCsrf().build()
                    .when().post(ENDPOINT, admin.getId())
                    .then().statusCode(204);
            assertThat(Mailpit.latestRecipient()).isEqualTo(admin.getEmail());
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void returns403() {
            spec().withJwt(create(Role.EDITOR)).withCsrf().build()
                    .when().post(ENDPOINT, create(Role.EDITOR).getId())
                    .then().statusCode(403);
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().withCsrf().build()
                    .when().post(ENDPOINT, create(Role.EDITOR).getId())
                    .then().statusCode(401);
        }
    }
}
