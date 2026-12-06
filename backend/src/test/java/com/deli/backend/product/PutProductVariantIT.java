package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import java.math.BigDecimal;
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
import com.deli.backend.common.factory.product.ProductFactoryOptions;
import com.deli.backend.common.factory.product.ProductVariantFactoryOptions;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductVariant;
import com.deli.backend.product.entities.UnitOfMeasure;
import com.deli.backend.user.entities.User;

class PutProductVariantIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/products/{productId}/variants/{variantId}";

    @Autowired
    public PutProductVariantIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User createAdmin() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build());
    }

    /** "Small" (200 g, 8.50 / 5.00, active) and "Large" (active unless {@code largeActive} is false). */
    private Product createProduct(boolean largeActive) {
        return getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                .variants(List.of(
                        ProductVariantFactoryOptions.builder().label("Small")
                                .unitSize(new BigDecimal("200"), UnitOfMeasure.G)
                                .price(new BigDecimal("8.50")).wholesalePrice(new BigDecimal("5.00")).build(),
                        ProductVariantFactoryOptions.builder().label("Large").active(largeActive).build()))
                .build());
    }

    private List<ProductVariant> variantsOf(Product product) {
        return getTestFixture().getProductFactory().findVariants(product.getId());
    }

    private ProductVariant small(Product product) {
        return variantsOf(product).get(0);
    }

    /** A full, valid body; tests override or null out single fields. */
    private static Map<String, Object> body(String label, boolean active) {
        Map<String, Object> body = new HashMap<>();
        body.put("label", label);
        body.put("unitSize", "250");
        body.put("unitSizeUom", "G");
        body.put("price", "9.50");
        body.put("wholesalePrice", "6");
        body.put("active", active);
        return body;
    }

    @Nested
    class WithAdminJwt {

        @Test
        void fullBody_returns200AndReplacesEveryField() {
            Product product = createProduct(true);
            ProductVariant small = small(product);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body(" Medium ", false))
                    .when().put(ENDPOINT, product.getId(), small.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/variant.json"))
                    .body("id", equalTo(small.getId().toString()))
                    .body("label", equalTo("Medium"))
                    .body("unitSize", equalTo("250.00"))
                    .body("unitSizeUom", equalTo("G"))
                    .body("price", equalTo("9.50"))
                    .body("wholesalePrice", equalTo("6.00"))
                    .body("sortOrder", equalTo(0))
                    .body("active", equalTo(false));

            ProductVariant reloaded = small(product);
            assertThat(reloaded.getLabel()).isEqualTo("Medium");
            assertThat(reloaded.getUnitSize()).isEqualByComparingTo("250");
            assertThat(reloaded.getPrice()).isEqualByComparingTo("9.50");
            assertThat(reloaded.isActive()).isFalse();
        }

        @Test
        void nullSizeAndPrices_clearsThem() {
            Product product = createProduct(true);
            Map<String, Object> body = body("Small", true);
            body.put("unitSize", null);
            body.put("unitSizeUom", null);
            body.put("price", null);
            body.put("wholesalePrice", null);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body)
                    .when().put(ENDPOINT, product.getId(), small(product).getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/variant.json"))
                    .body("unitSize", nullValue())
                    .body("unitSizeUom", nullValue())
                    .body("price", nullValue())
                    .body("wholesalePrice", nullValue());

            ProductVariant reloaded = small(product);
            assertThat(reloaded.getUnitSize()).isNull();
            assertThat(reloaded.getPrice()).isNull();
            assertThat(reloaded.getWholesalePrice()).isNull();
        }

        @Test
        void changingOnlyTheCaseOfItsOwnLabel_returns200() {
            Product product = createProduct(true);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body("SMALL", true))
                    .when().put(ENDPOINT, product.getId(), small(product).getId())
                    .then()
                    .statusCode(200)
                    .body("label", equalTo("SMALL"));
        }

        @Test
        void labelOfAnotherVariantInAnyCase_returns400OnLabel() {
            Product product = createProduct(true);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body("large", true))
                    .when().put(ENDPOINT, product.getId(), small(product).getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.label", notNullValue());

            assertThat(small(product).getLabel()).isEqualTo("Small");
        }

        @Test
        void deactivatingWhenAnotherIsActive_returns200() {
            Product product = createProduct(true);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body("Small", false))
                    .when().put(ENDPOINT, product.getId(), small(product).getId())
                    .then()
                    .statusCode(200)
                    .body("active", equalTo(false));
        }

        @Test
        void deactivatingTheLastActiveVariant_returns409AndChangesNothing() {
            Product product = createProduct(false);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body("Renamed", false))
                    .when().put(ENDPOINT, product.getId(), small(product).getId())
                    .then()
                    .statusCode(409)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/conflict"))
                    .body("detail", equalTo("'Small' is the only active variant of '" + product.getName()
                            + "'. Activate another variant first"));

            ProductVariant reloaded = small(product);
            assertThat(reloaded.isActive()).isTrue();
            assertThat(reloaded.getLabel()).isEqualTo("Small");
        }

        @Test
        void editingTheLastActiveVariantWhileKeepingItActive_returns200() {
            Product product = createProduct(false);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body("Renamed", true))
                    .when().put(ENDPOINT, product.getId(), small(product).getId())
                    .then()
                    .statusCode(200)
                    .body("label", equalTo("Renamed"));
        }

        @Test
        void missingActiveAndUnitWithoutSize_returns400WithBoth() {
            Product product = createProduct(true);
            Map<String, Object> body = body("Small", true);
            body.remove("active");
            body.put("unitSize", null);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body)
                    .when().put(ENDPOINT, product.getId(), small(product).getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.active", notNullValue())
                    .body("errors.unitSize", notNullValue());
        }

        @Test
        void variantOfAnotherProduct_returns404AndChangesNothing() {
            Product product = createProduct(true);
            Product other = createProduct(true);
            ProductVariant othersVariant = small(other);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body("Hijacked", true))
                    .when().put(ENDPOINT, product.getId(), othersVariant.getId())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/not-found"));

            assertThat(small(other).getLabel()).isEqualTo("Small");
        }

        @Test
        void unknownProduct_returns404() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body("Small", true))
                    .when().put(ENDPOINT, UUID.randomUUID(), UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/not-found"));
        }

        @Test
        void withoutCsrf_returns403() {
            Product product = createProduct(true);

            spec().withJwt(createAdmin())
                    .build()
                    .body(body("Medium", true))
                    .when().put(ENDPOINT, product.getId(), small(product).getId())
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));

            assertThat(small(product).getLabel()).isEqualTo("Small");
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void fullBody_returns200AndSaves() {
            Product product = createProduct(true);
            User editor = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().role(Role.EDITOR).build());

            spec().withJwt(editor).withCsrf()
                    .build()
                    .body(body("Medium", true))
                    .when().put(ENDPOINT, product.getId(), small(product).getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/variant.json"));

            assertThat(small(product).getLabel()).isEqualTo("Medium");
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            Product product = createProduct(true);

            spec().withExpiredJwt(createAdmin()).withCsrf()
                    .build()
                    .body(body("Medium", true))
                    .when().put(ENDPOINT, product.getId(), small(product).getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithInvalidJwt {

        @Test
        void returns401() {
            Product product = createProduct(true);

            spec().withInvalidJwt().withCsrf()
                    .build()
                    .body(body("Medium", true))
                    .when().put(ENDPOINT, product.getId(), small(product).getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            Product product = createProduct(true);

            spec().withCsrf()
                    .build()
                    .body(body("Medium", true))
                    .when().put(ENDPOINT, product.getId(), small(product).getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertThat(small(product).getLabel()).isEqualTo("Small");
        }
    }
}
