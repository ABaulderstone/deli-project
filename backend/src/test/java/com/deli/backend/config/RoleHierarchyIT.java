package com.deli.backend.config;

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
 * MAINTAINER > ADMIN > EDITOR: the maintainer gets through both the URL rule (anyRequest needs
 * EDITOR) and method security (@CanManageCatalog lists ADMIN and EDITOR, not MAINTAINER).
 */
class RoleHierarchyIT extends IntegrationTestSuite {

    @Autowired
    public RoleHierarchyIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User user(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    @Test
    void maintainer_passesTheUrlRule() {
        spec().withJwt(user(Role.MAINTAINER)).build()
                .when().get("/products")
                .then().statusCode(200);
    }

    @Test
    void maintainer_passesMethodSecurityWrittenForAdminsAndEditors() {
        spec().withJwt(user(Role.MAINTAINER)).withCsrf().build()
                .body(Map.of("name", "Maintained Olives"))
                .when().post("/categories")
                .then().statusCode(201);
    }

    @Test
    void editor_stillPassesTheUrlRule() {
        spec().withJwt(user(Role.EDITOR)).build()
                .when().get("/products")
                .then().statusCode(200);
    }
}
