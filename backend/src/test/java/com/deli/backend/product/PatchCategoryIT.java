package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

import java.util.Map;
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
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.Category;
import com.deli.backend.user.entities.User;

class PatchCategoryIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/categories/{id}";

    private final CategoryRepository categoryRepository;

    @Autowired
    public PatchCategoryIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            CategoryRepository categoryRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.categoryRepository = categoryRepository;
    }

    private User createAdmin() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build());
    }

    private Category createDairy() {
        return getTestFixture().getCategoryFactory()
                .create(CategoryFactoryOptions.builder().name("Dairy").slug("dairy").sortOrder(1).build());
    }

    private Category reload(Category category) {
        return categoryRepository.findById(category.getId()).orElseThrow();
    }

    @Nested
    class WithAdminJwt {

        @Test
        void nameOnly_returns200AndKeepsSlug() {
            Category dairy = createDairy();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("name", "Dairy & Eggs"))
                    .when().patch(ENDPOINT, dairy.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/category.json"))
                    .body("name", equalTo("Dairy & Eggs"))
                    .body("slug", equalTo("dairy"))
                    .body("sortOrder", equalTo(1))
                    .body("active", equalTo(true));

            assertThat(reload(dairy).getName()).isEqualTo("Dairy & Eggs");
        }

        @Test
        void allFields_returns200AndPersists() {
            Category dairy = createDairy();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("name", "Cheese", "slug", "Fine Cheese", "sortOrder", 5, "active", false))
                    .when().patch(ENDPOINT, dairy.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/category.json"))
                    .body("name", equalTo("Cheese"))
                    .body("slug", equalTo("fine-cheese"))
                    .body("sortOrder", equalTo(5))
                    .body("active", equalTo(false));

            Category reloaded = reload(dairy);
            assertThat(reloaded.getSlug()).isEqualTo("fine-cheese");
            assertThat(reloaded.isActive()).isFalse();
        }

        @Test
        void ownSlug_returns200() {
            Category dairy = createDairy();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("slug", "dairy"))
                    .when().patch(ENDPOINT, dairy.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/category.json"))
                    .body("slug", equalTo("dairy"));
        }

        @Test
        void blankSlug_regeneratesFromCurrentName() {
            Category category = getTestFixture().getCategoryFactory()
                    .create(CategoryFactoryOptions.builder().name("Olives & Antipasti").slug("old-olives").build());

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("slug", ""))
                    .when().patch(ENDPOINT, category.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/category.json"))
                    .body("slug", equalTo("olives-antipasti"));

            assertThat(reload(category).getSlug()).isEqualTo("olives-antipasti");
        }

        @Test
        void whitespaceSlug_isTreatedAsBlank() {
            Category category = getTestFixture().getCategoryFactory()
                    .create(CategoryFactoryOptions.builder().name("Olives").slug("old-olives").build());

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("slug", "   "))
                    .when().patch(ENDPOINT, category.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/category.json"))
                    .body("slug", equalTo("olives"));
        }

        @Test
        void blankSlugWithNewName_regeneratesFromNewName() {
            Category dairy = createDairy();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("name", "Fine Cheese", "slug", ""))
                    .when().patch(ENDPOINT, dairy.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/category.json"))
                    .body("name", equalTo("Fine Cheese"))
                    .body("slug", equalTo("fine-cheese"));
        }

        @Test
        void blankSlugCollidingWithAnotherCategory_appendsSuffixInsteadOf409() {
            getTestFixture().getCategoryFactory().create(CategoryFactoryOptions.builder().slug("cheese").build());
            Category category = getTestFixture().getCategoryFactory()
                    .create(CategoryFactoryOptions.builder().name("Cheese").slug("old-cheese").build());

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("slug", ""))
                    .when().patch(ENDPOINT, category.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/category.json"))
                    .body("slug", equalTo("cheese-2"));
        }

        @Test
        void blankSlugRegeneratingOwnSlug_keepsItWithoutSuffix() {
            Category dairy = createDairy(); // name "Dairy", slug "dairy"

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("slug", ""))
                    .when().patch(ENDPOINT, dairy.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/category.json"))
                    .body("slug", equalTo("dairy"));
        }

        @Test
        void slugTakenByAnotherCategory_returns409AndDoesNotUpdate() {
            Category dairy = createDairy();
            getTestFixture().getCategoryFactory().create(CategoryFactoryOptions.builder().slug("cheese").build());

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("slug", "cheese"))
                    .when().patch(ENDPOINT, dairy.getId())
                    .then()
                    .statusCode(409)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/conflict"));

            assertThat(reload(dairy).getSlug()).isEqualTo("dairy");
        }

        @Test
        void blankName_returns400() {
            Category dairy = createDairy();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("name", "   "))
                    .when().patch(ENDPOINT, dairy.getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.name", notNullValue());

            assertThat(reload(dairy).getName()).isEqualTo("Dairy");
        }

        @Test
        void negativeSortOrder_returns400() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("sortOrder", -1))
                    .when().patch(ENDPOINT, createDairy().getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.sortOrder", notNullValue());
        }

        @Test
        void unknownId_returns404() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("name", "Cheese"))
                    .when().patch(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/not-found"));
        }

        @Test
        void withoutCsrf_returns403() {
            spec().withJwt(createAdmin())
                    .build()
                    .body(Map.of("name", "Cheese"))
                    .when().patch(ENDPOINT, createDairy().getId())
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));
        }
    }

    @Nested
    class WithEditorJwt {

        // editors have the same catalog permissions as admins (@CanManageCatalog)
        @Test
        void validBody_returns200AndUpdates() {
            Category dairy = createDairy();
            User editor = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().role(Role.EDITOR).build());

            spec().withJwt(editor).withCsrf()
                    .build()
                    .body(Map.of("name", "Cheese", "active", false))
                    .when().patch(ENDPOINT, dairy.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/category.json"))
                    .body("name", equalTo("Cheese"))
                    .body("active", equalTo(false));

            Category reloaded = reload(dairy);
            assertThat(reloaded.getName()).isEqualTo("Cheese");
            assertThat(reloaded.isActive()).isFalse();
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("name", "Cheese"))
                    .when().patch(ENDPOINT, createDairy().getId())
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
                    .body(Map.of("name", "Cheese"))
                    .when().patch(ENDPOINT, createDairy().getId())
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
                    .body(Map.of("name", "Cheese"))
                    .when().patch(ENDPOINT, createDairy().getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
