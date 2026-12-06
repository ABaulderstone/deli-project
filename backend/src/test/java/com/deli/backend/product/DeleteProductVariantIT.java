package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;

import java.util.Arrays;
import java.util.List;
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

class DeleteProductVariantIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/products/{productId}/variants/{variantId}";

    @Autowired
    public DeleteProductVariantIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User createAdmin() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build());
    }

    /** One variant per flag, labelled "V1", "V2", ..., active or not as given. */
    private Product createProduct(Boolean... active) {
        int[] n = { 0 };
        return getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                .name("Brie")
                .slug("brie-" + UUID.randomUUID().toString().substring(0, 8))
                .variants(Arrays.stream(active)
                        .map(a -> ProductVariantFactoryOptions.builder().label("V" + (++n[0])).active(a).build())
                        .toList())
                .build());
    }

    private List<ProductVariant> variantsOf(Product product) {
        return getTestFixture().getProductFactory().findVariants(product.getId());
    }

    @Nested
    class WithAdminJwt {

        @Test
        void oneOfTwoActive_returns204AndDeletesOnlyIt() {
            Product product = createProduct(true, true);
            ProductVariant first = variantsOf(product).get(0);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, product.getId(), first.getId())
                    .then()
                    .statusCode(204)
                    .body(emptyString());

            assertThat(variantsOf(product)).extracting(ProductVariant::getLabel).containsExactly("V2");
        }

        @Test
        void inactiveVariantWhileAnotherIsActive_returns204() {
            Product product = createProduct(true, false);
            ProductVariant inactive = variantsOf(product).get(1);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, product.getId(), inactive.getId())
                    .then()
                    .statusCode(204);

            assertThat(variantsOf(product)).extracting(ProductVariant::getLabel).containsExactly("V1");
        }

        @Test
        void onlyVariant_returns409AndKeepsIt() {
            Product product = createProduct(true);
            ProductVariant only = variantsOf(product).get(0);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, product.getId(), only.getId())
                    .then()
                    .statusCode(409)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/conflict"))
                    .body("detail", equalTo("'V1' is the only variant of 'Brie'. A product needs at least one variant"));

            assertThat(variantsOf(product)).hasSize(1);
        }

        @Test
        void lastActiveVariant_returns409AndKeepsIt() {
            Product product = createProduct(false, true, false);
            ProductVariant lastActive = variantsOf(product).get(1);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, product.getId(), lastActive.getId())
                    .then()
                    .statusCode(409)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("detail", equalTo("'V2' is the only active variant of 'Brie'. Activate another variant first"));

            assertThat(variantsOf(product)).hasSize(3);
        }

        @Test
        void variantOfAnotherProduct_returns404AndKeepsIt() {
            Product product = createProduct(true, true);
            Product other = createProduct(true, true);
            ProductVariant othersVariant = variantsOf(other).get(0);

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, product.getId(), othersVariant.getId())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/not-found"));

            assertThat(variantsOf(other)).hasSize(2);
        }

        @Test
        void unknownProduct_returns404() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, UUID.randomUUID(), UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/not-found"));
        }

        @Test
        void withoutCsrf_returns403() {
            Product product = createProduct(true, true);

            spec().withJwt(createAdmin())
                    .build()
                    .when().delete(ENDPOINT, product.getId(), variantsOf(product).get(0).getId())
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));

            assertThat(variantsOf(product)).hasSize(2);
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void oneOfTwo_returns204AndDeletes() {
            Product product = createProduct(true, true);
            User editor = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().role(Role.EDITOR).build());

            spec().withJwt(editor).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, product.getId(), variantsOf(product).get(1).getId())
                    .then()
                    .statusCode(204);

            assertThat(variantsOf(product)).extracting(ProductVariant::getLabel).containsExactly("V1");
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            Product product = createProduct(true, true);

            spec().withExpiredJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, product.getId(), variantsOf(product).get(0).getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithInvalidJwt {

        @Test
        void returns401() {
            Product product = createProduct(true, true);

            spec().withInvalidJwt().withCsrf()
                    .build()
                    .when().delete(ENDPOINT, product.getId(), variantsOf(product).get(0).getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            Product product = createProduct(true, true);

            spec().withCsrf()
                    .build()
                    .when().delete(ENDPOINT, product.getId(), variantsOf(product).get(0).getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertThat(variantsOf(product)).hasSize(2);
        }
    }
}
