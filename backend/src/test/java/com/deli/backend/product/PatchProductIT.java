package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import java.util.HashMap;
import java.util.List;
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
import com.deli.backend.common.factory.product.ProductFactoryOptions;
import com.deli.backend.common.factory.product.ProductVariantFactoryOptions;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;
import com.deli.backend.user.entities.User;

class PatchProductIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/products/{id}";

    @Autowired
    public PatchProductIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User createAdmin() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build());
    }

    private Product createBrie() {
        return getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                .name("Brie").slug("brie").description("Soft and creamy").sortOrder(1)
                .variants(List.of(ProductVariantFactoryOptions.builder().label("200g").build(),
                        ProductVariantFactoryOptions.builder().label("500g").build()))
                .build());
    }

    private Product reload(Product product) {
        return getTestFixture().getProductFactory().findById(product.getId());
    }

    @Nested
    class WithAdminJwt {

        @Test
        void nameOnly_returns200AndKeepsEverythingElse() {
            Product brie = createBrie();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("name", "Brie de Meaux"))
                    .when().patch(ENDPOINT, brie.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"))
                    .body("name", equalTo("Brie de Meaux"))
                    .body("slug", equalTo("brie"))
                    .body("description", equalTo("Soft and creamy"))
                    .body("sortOrder", equalTo(1))
                    .body("active", equalTo(true))
                    .body("category.id", equalTo(brie.getCategory().getId().toString()))
                    .body("variants.label", equalTo(List.of("200g", "500g")));

            assertThat(reload(brie).getName()).isEqualTo("Brie de Meaux");
        }

        @Test
        void allFields_returns200AndPersists() {
            Product brie = createBrie();
            // inactive categories are allowed, as on create
            Category cheese = getTestFixture().getCategoryFactory()
                    .create(CategoryFactoryOptions.builder().name("Cheese").active(false).build());
            Map<String, Object> body = Map.of("categoryId", cheese.getId(), "name", "Brie de Meaux",
                    "slug", "Brie de Meaux AOP", "description", "  Line one\nLine two  ", "sortOrder", 4,
                    "active", false);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body)
                    .when().patch(ENDPOINT, brie.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"))
                    .body("category.id", equalTo(cheese.getId().toString()))
                    .body("category.name", equalTo("Cheese"))
                    .body("category.active", equalTo(false))
                    .body("slug", equalTo("brie-de-meaux-aop"))
                    .body("description", equalTo("Line one\nLine two"))
                    .body("sortOrder", equalTo(4))
                    .body("active", equalTo(false))
                    .body("variants", hasSize(2));

            Product reloaded = reload(brie);
            assertThat(reloaded.getSlug()).isEqualTo("brie-de-meaux-aop");
            assertThat(reloaded.getDescription()).isEqualTo("Line one\nLine two");
            assertThat(reloaded.isActive()).isFalse();
        }

        @Test
        void blankDescription_clearsIt() {
            Product brie = createBrie();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("description", "   "))
                    .when().patch(ENDPOINT, brie.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"))
                    .body("description", nullValue());

            assertThat(reload(brie).getDescription()).isNull();
        }

        @Test
        void nullDescription_leavesItUnchanged() {
            Product brie = createBrie();
            Map<String, Object> body = new HashMap<>();
            body.put("description", null);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body)
                    .when().patch(ENDPOINT, brie.getId())
                    .then()
                    .statusCode(200)
                    .body("description", equalTo("Soft and creamy"));
        }

        @Test
        void ownSlug_returns200WithoutSuffix() {
            Product brie = createBrie();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("slug", "brie"))
                    .when().patch(ENDPOINT, brie.getId())
                    .then()
                    .statusCode(200)
                    .body("slug", equalTo("brie"));
        }

        @Test
        void blankSlugWithNewName_regeneratesFromNewName() {
            Product brie = createBrie();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("name", "Fresh Brie", "slug", ""))
                    .when().patch(ENDPOINT, brie.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"))
                    .body("slug", equalTo("fresh-brie"));
        }

        @Test
        void blankSlugCollidingWithAnotherProduct_appendsSuffix() {
            getTestFixture().getProductFactory().create(ProductFactoryOptions.builder().slug("fresh-brie").build());
            Product brie = createBrie();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("name", "Fresh Brie", "slug", ""))
                    .when().patch(ENDPOINT, brie.getId())
                    .then()
                    .statusCode(200)
                    .body("slug", equalTo("fresh-brie-2"));
        }

        @Test
        void slugTakenByAnotherProduct_returns409AndDoesNotUpdate() {
            getTestFixture().getProductFactory().create(ProductFactoryOptions.builder().slug("camembert").build());
            Product brie = createBrie();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("name", "Camembert", "slug", "camembert"))
                    .when().patch(ENDPOINT, brie.getId())
                    .then()
                    .statusCode(409)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/conflict"))
                    .body("detail", equalTo("Slug 'camembert' already exists"));

            Product reloaded = reload(brie);
            assertThat(reloaded.getSlug()).isEqualTo("brie");
            assertThat(reloaded.getName()).isEqualTo("Brie");
        }

        @Test
        void unknownCategory_returns400OnCategoryId() {
            Product brie = createBrie();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("categoryId", UUID.randomUUID(), "name", "Changed"))
                    .when().patch(ENDPOINT, brie.getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.categoryId", equalTo(List.of("Category not found")));

            assertThat(reload(brie).getName()).isEqualTo("Brie");
        }

        @Test
        void blankNameAndNegativeSortOrder_returns400WithBoth() {
            Product brie = createBrie();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("name", "  ", "sortOrder", -1))
                    .when().patch(ENDPOINT, brie.getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.name", notNullValue())
                    .body("errors.sortOrder", notNullValue());

            assertThat(reload(brie).getName()).isEqualTo("Brie");
        }

        @Test
        void unknownId_returns404() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("name", "Brie"))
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
                    .body(Map.of("name", "Changed"))
                    .when().patch(ENDPOINT, createBrie().getId())
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void validBody_returns200AndUpdates() {
            Product brie = createBrie();
            User editor = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().role(Role.EDITOR).build());

            spec().withJwt(editor).withCsrf()
                    .build()
                    .body(Map.of("name", "Brie de Meaux", "active", false))
                    .when().patch(ENDPOINT, brie.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"));

            Product reloaded = reload(brie);
            assertThat(reloaded.getName()).isEqualTo("Brie de Meaux");
            assertThat(reloaded.isActive()).isFalse();
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("name", "Changed"))
                    .when().patch(ENDPOINT, createBrie().getId())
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
                    .body(Map.of("name", "Changed"))
                    .when().patch(ENDPOINT, createBrie().getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            Product brie = createBrie();

            spec().withCsrf()
                    .build()
                    .body(Map.of("name", "Changed"))
                    .when().patch(ENDPOINT, brie.getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertThat(reload(brie).getName()).isEqualTo("Brie");
        }
    }
}
