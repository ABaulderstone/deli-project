package com.deli.backend.user;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;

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

class GetUsersIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/users";

    @Autowired
    public GetUsersIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User create(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    @Nested
    class WithAdminJwt {

        @Test
        void listsEveryone_includingTheSupportAccount_withoutPasswordHashes() {
            User admin = create(Role.ADMIN);
            User maintainer = create(Role.MAINTAINER);
            User invited = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().invitePending(true).build());

            spec().withJwt(admin).build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/user-list.json"))
                    .body("email", hasItems(admin.getEmail(), maintainer.getEmail(), invited.getEmail()))
                    .body("find { it.email == '" + invited.getEmail() + "' }.invitePending",
                            equalTo(true))
                    .body(not(containsString("passwordHash")));
        }
    }

    @Nested
    class WithMaintainerJwt {

        @Test
        void returns200() {
            spec().withJwt(create(Role.MAINTAINER)).build()
                    .when().get(ENDPOINT)
                    .then().statusCode(200);
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void returns403() {
            spec().withJwt(create(Role.EDITOR)).build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/access-denied"));
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(create(Role.ADMIN)).build()
                    .when().get(ENDPOINT)
                    .then().statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithInvalidJwt {

        @Test
        void returns401() {
            spec().withInvalidJwt().build()
                    .when().get(ENDPOINT)
                    .then().statusCode(401);
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().build()
                    .when().get(ENDPOINT)
                    .then().statusCode(401);
        }
    }
}
