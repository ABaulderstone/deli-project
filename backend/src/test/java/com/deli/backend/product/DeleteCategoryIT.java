package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;

import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.product.CategoryFactoryOptions;
import com.deli.backend.common.factory.product.ProductFactoryOptions;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.Category;
import com.deli.backend.user.entities.User;

class DeleteCategoryIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/categories/{id}";

    private final CategoryRepository categoryRepository;

    @Autowired
    public DeleteCategoryIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            CategoryRepository categoryRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.categoryRepository = categoryRepository;
    }

    private User createAdmin() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build());
    }

    private boolean exists(Category category) {
        return categoryRepository.existsById(category.getId());
    }

    @Nested
    class WithAdminJwt {

        @Test
        void existingCategory_returns204AndDeletes() {
            Category category = getTestFixture().getCategoryFactory().create();
            Category untouched = getTestFixture().getCategoryFactory().create();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, category.getId())
                    .then()
                    .statusCode(204)
                    .body(emptyString());

            assertThat(exists(category)).isFalse();
            assertThat(exists(untouched)).isTrue();
        }

        @Test
        void categoryWithProducts_returns409AndDeletesNothing() {
            Category category = getTestFixture().getCategoryFactory()
                    .create(CategoryFactoryOptions.builder().name("Cheese").build());
            getTestFixture().getProductFactory().create(ProductFactoryOptions.builder().category(category).build());

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, category.getId())
                    .then()
                    .statusCode(409)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/conflict"))
                    .body("detail", equalTo("Category 'Cheese' still has 1 product. Move or delete them first"));

            assertThat(exists(category)).isTrue();
            assertThat(getTestFixture().getProductFactory().repoEmpty()).isFalse();
        }

        @Test
        void unknownId_returns404() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/not-found"));
        }

        @Test
        void withoutCsrf_returns403AndDoesNotDelete() {
            Category category = getTestFixture().getCategoryFactory().create();

            spec().withJwt(createAdmin())
                    .build()
                    .when().delete(ENDPOINT, category.getId())
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));

            assertThat(exists(category)).isTrue();
        }
    }

    @Nested
    class WithEditorJwt {

        // editors have the same catalog permissions as admins (@CanManageCatalog)
        @Test
        void existingCategory_returns204AndDeletes() {
            Category category = getTestFixture().getCategoryFactory().create();
            User editor = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().role(Role.EDITOR).build());

            spec().withJwt(editor).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, category.getId())
                    .then()
                    .statusCode(204)
                    .body(emptyString());

            assertThat(exists(category)).isFalse();
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            Category category = getTestFixture().getCategoryFactory().create();

            spec().withExpiredJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, category.getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertThat(exists(category)).isTrue();
        }
    }

    @Nested
    class WithInvalidJwt {

        @Test
        void returns401() {
            Category category = getTestFixture().getCategoryFactory().create();

            spec().withInvalidJwt().withCsrf()
                    .build()
                    .when().delete(ENDPOINT, category.getId())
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

            spec().withCsrf()
                    .build()
                    .when().delete(ENDPOINT, category.getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertThat(exists(category)).isTrue();
        }
    }
}
