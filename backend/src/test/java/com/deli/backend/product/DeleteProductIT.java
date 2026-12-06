package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.endsWith;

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
import com.deli.backend.common.factory.product.ProductImageFactoryOptions;
import com.deli.backend.common.factory.product.ProductVariantFactoryOptions;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductImage;
import com.deli.backend.user.entities.User;

class DeleteProductIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/products/{id}";

    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final CategoryRepository categoryRepository;

    @Autowired
    public DeleteProductIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            ProductRepository productRepository, ProductVariantRepository variantRepository,
            CategoryRepository categoryRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.categoryRepository = categoryRepository;
    }

    private User createAdmin() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build());
    }

    private Product createProductWithTwoVariants() {
        return getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                .variants(List.of(ProductVariantFactoryOptions.builder().build(),
                        ProductVariantFactoryOptions.builder().build()))
                .build());
    }

    @Nested
    class WithAdminJwt {

        @Test
        void existingProduct_returns204AndDeletesItsVariantsOnly() {
            Product product = createProductWithTwoVariants();
            Product untouched = getTestFixture().getProductFactory().create();

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, product.getId())
                    .then()
                    .statusCode(204)
                    .body(emptyString());

            assertThat(productRepository.existsById(product.getId())).isFalse();
            assertThat(productRepository.existsById(untouched.getId())).isTrue();
            // only the untouched product's single variant is left; the category stays
            assertThat(variantRepository.count()).isEqualTo(1);
            assertThat(categoryRepository.existsById(product.getCategory().getId())).isTrue();
        }

        @Test
        void productWithImage_alsoDeletesTheImageFile() {
            Product product = createProductWithTwoVariants();
            ProductImage image = getTestFixture().getProductImageFactory()
                    .create(ProductImageFactoryOptions.builder().product(product).build());

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, product.getId())
                    .then()
                    .statusCode(204);

            assertThat(getTestFixture().getProductImageFactory().repoEmpty()).isTrue();
            assertThat(getTestFixture().getProductImageFactory().publishedExists(image.getStorageKey())).isFalse();
        }

        @Test
        void unknownId_returns404() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/not-found"));
        }

        @Test
        void withoutCsrf_returns403AndKeepsProduct() {
            Product product = createProductWithTwoVariants();

            spec().withJwt(createAdmin())
                    .build()
                    .when().delete(ENDPOINT, product.getId())
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));

            assertThat(productRepository.existsById(product.getId())).isTrue();
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void existingProduct_returns204AndDeletes() {
            Product product = createProductWithTwoVariants();
            User editor = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().role(Role.EDITOR).build());

            spec().withJwt(editor).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, product.getId())
                    .then()
                    .statusCode(204);

            assertThat(getTestFixture().getProductFactory().repoEmpty()).isTrue();
            assertThat(getTestFixture().getProductVariantFactory().repoEmpty()).isTrue();
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(createAdmin()).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, createProductWithTwoVariants().getId())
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
                    .when().delete(ENDPOINT, createProductWithTwoVariants().getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401AndKeepsProduct() {
            Product product = createProductWithTwoVariants();

            spec().withCsrf()
                    .build()
                    .when().delete(ENDPOINT, product.getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertThat(productRepository.existsById(product.getId())).isTrue();
        }
    }
}
