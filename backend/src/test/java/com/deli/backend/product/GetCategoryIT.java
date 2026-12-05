package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;

import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.product.CategoryFactoryOptions;
import com.deli.backend.product.entities.Category;

class GetCategoryIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/categories/{id}";

    @Autowired
    public GetCategoryIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @Nested
    class WithValidJwt {

        @Test
        void existingCategory_returns200() {
            Category category = getTestFixture().getCategoryFactory()
                    .create(CategoryFactoryOptions.builder().name("Dairy").slug("dairy").build());

            spec().withJwt(getTestFixture().getUserFactory().create())
                    .build()
                    .when().get(ENDPOINT, category.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/category.json"))
                    .body("id", equalTo(category.getId().toString()))
                    .body("name", equalTo("Dairy"))
                    .body("slug", equalTo("dairy"));
        }

        @Test
        void unknownId_returns404() {
            spec().withJwt(getTestFixture().getUserFactory().create())
                    .build()
                    .when().get(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .contentType("application/problem+json")
                    .body("type", endsWith("/problems/not-found"));
        }

        @Test
        void malformedId_returns400() {
            spec().withJwt(getTestFixture().getUserFactory().create())
                    .build()
                    .when().get(ENDPOINT, "not-a-uuid")
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            Category category = getTestFixture().getCategoryFactory().create();

            spec().withExpiredJwt(getTestFixture().getUserFactory().create())
                    .build()
                    .when().get(ENDPOINT, category.getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithInvalidJwt {

        @Test
        void returns401() {
            Category category = getTestFixture().getCategoryFactory().create();

            spec().withInvalidJwt()
                    .build()
                    .when().get(ENDPOINT, category.getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            Category category = getTestFixture().getCategoryFactory().create();

            spec()
                    .build()
                    .when().get(ENDPOINT, category.getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
