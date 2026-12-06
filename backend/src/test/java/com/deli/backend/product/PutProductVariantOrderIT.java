package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

import java.util.Arrays;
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
import com.deli.backend.common.factory.product.ProductFactoryOptions;
import com.deli.backend.common.factory.product.ProductVariantFactoryOptions;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductVariant;
import com.deli.backend.user.entities.User;

class PutProductVariantOrderIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/products/{productId}/variants/order";

    @Autowired
    public PutProductVariantOrderIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User createAdmin() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build());
    }

    /** Variants "A", "B", "C" in that order. */
    private Product createProduct() {
        return getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                .variants(List.of(ProductVariantFactoryOptions.builder().label("A").build(),
                        ProductVariantFactoryOptions.builder().label("B").build(),
                        ProductVariantFactoryOptions.builder().label("C").build()))
                .build());
    }

    private List<ProductVariant> variantsOf(Product product) {
        return getTestFixture().getProductFactory().findVariants(product.getId());
    }

    /** The product's variant ids, picked by label, e.g. {@code ids(product, "C", "A", "B")}. */
    private List<UUID> ids(Product product, String... labels) {
        List<ProductVariant> variants = variantsOf(product);
        return Arrays.stream(labels)
                .map(label -> variants.stream().filter(v -> v.getLabel().equals(label)).findFirst().orElseThrow()
                        .getId())
                .toList();
    }

    private List<String> storedOrder(Product product) {
        return variantsOf(product).stream().map(ProductVariant::getLabel).toList();
    }

    @Nested
    class WithAdminJwt {

        @Test
        void everyVariantOnce_returns200WithProductInNewOrder() {
            Product product = createProduct();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("variantIds", ids(product, "C", "A", "B")))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"))
                    .body("id", equalTo(product.getId().toString()))
                    .body("category.id", equalTo(product.getCategory().getId().toString()))
                    .body("variants.label", equalTo(List.of("C", "A", "B")))
                    .body("variants.sortOrder", equalTo(List.of(0, 1, 2)));

            assertThat(storedOrder(product)).containsExactly("C", "A", "B");
        }

        @Test
        void missingVariant_returns400AndKeepsOrder() {
            Product product = createProduct();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("variantIds", ids(product, "C", "A")))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.variantIds", equalTo(List.of("must list each of the product's variants exactly once")));

            assertThat(storedOrder(product)).containsExactly("A", "B", "C");
        }

        @Test
        void duplicateId_returns400() {
            Product product = createProduct();
            List<UUID> ids = ids(product, "A", "B", "C");

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("variantIds", List.of(ids.get(0), ids.get(1), ids.get(1))))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.variantIds", notNullValue());
        }

        @Test
        void foreignOrUnknownId_returns400() {
            Product product = createProduct();
            Product other = createProduct();
            List<UUID> ids = ids(product, "A", "B");

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("variantIds", List.of(ids.get(0), ids.get(1), ids(other, "C").get(0))))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.variantIds", notNullValue());

            assertThat(storedOrder(other)).containsExactly("A", "B", "C");
        }

        @Test
        void emptyList_returns400() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("variantIds", List.of()))
                    .when().put(ENDPOINT, createProduct().getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.variantIds", notNullValue());
        }

        @Test
        void unknownProduct_returns404() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("variantIds", List.of(UUID.randomUUID())))
                    .when().put(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/not-found"));
        }

        @Test
        void withoutCsrf_returns403() {
            Product product = createProduct();

            spec().withJwt(createAdmin())
                    .build()
                    .body(Map.of("variantIds", ids(product, "C", "B", "A")))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));

            assertThat(storedOrder(product)).containsExactly("A", "B", "C");
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void everyVariantOnce_returns200AndSaves() {
            Product product = createProduct();
            User editor = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().role(Role.EDITOR).build());

            spec().withJwt(editor).withCsrf()
                    .build()
                    .body(Map.of("variantIds", ids(product, "B", "C", "A")))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"));

            assertThat(storedOrder(product)).containsExactly("B", "C", "A");
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            Product product = createProduct();

            spec().withExpiredJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("variantIds", ids(product, "C", "B", "A")))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithInvalidJwt {

        @Test
        void returns401() {
            Product product = createProduct();

            spec().withInvalidJwt().withCsrf()
                    .build()
                    .body(Map.of("variantIds", ids(product, "C", "B", "A")))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            Product product = createProduct();

            spec().withCsrf()
                    .build()
                    .body(Map.of("variantIds", ids(product, "C", "B", "A")))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertThat(storedOrder(product)).containsExactly("A", "B", "C");
        }
    }
}
