package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.endsWith;

import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.product.ProductImageFactory;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.ProductImage;
import com.deli.backend.user.entities.User;

class DeleteProductImageIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/products/{id}/image";

    private final ProductRepository productRepository;

    @Autowired
    public DeleteProductImageIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository, ProductRepository productRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.productRepository = productRepository;
    }

    private User createUser(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    private ProductImageFactory images() {
        return getTestFixture().getProductImageFactory();
    }

    @Nested
    class WithAdminJwt {

        @Test
        void existingImage_returns204AndDeletesTheRowAndTheFile() {
            ProductImage image = images().create();
            ProductImage untouched = images().create();

            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, image.getProduct().getId())
                    .then()
                    .statusCode(204)
                    .body(emptyString());

            assertThat(images().publishedExists(image.getStorageKey())).isFalse();
            assertThat(images().publishedExists(untouched.getStorageKey())).isTrue();
            assertThat(productRepository.existsById(image.getProduct().getId())).isTrue();
        }

        @Test
        void productWithoutImage_returns404() {
            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, getTestFixture().getProductFactory().create().getId())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("detail", endsWith("has no image"));
        }

        @Test
        void unknownProduct_returns404() {
            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .body("type", endsWith("/problems/not-found"));
        }

        @Test
        void withoutCsrf_returns403AndKeepsTheImage() {
            ProductImage image = images().create();

            spec().withJwt(createUser(Role.ADMIN))
                    .build()
                    .when().delete(ENDPOINT, image.getProduct().getId())
                    .then()
                    .statusCode(403)
                    .body("type", endsWith("/problems/csrf-token-invalid"));

            assertThat(images().repoEmpty()).isFalse();
            assertThat(images().publishedExists(image.getStorageKey())).isTrue();
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void existingImage_returns204() {
            ProductImage image = images().create();

            spec().withJwt(createUser(Role.EDITOR)).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, image.getProduct().getId())
                    .then()
                    .statusCode(204);

            assertThat(images().repoEmpty()).isTrue();
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .when().delete(ENDPOINT, images().create().getProduct().getId())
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
                    .when().delete(ENDPOINT, images().create().getProduct().getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401AndKeepsTheImage() {
            ProductImage image = images().create();

            spec().withCsrf()
                    .build()
                    .when().delete(ENDPOINT, image.getProduct().getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertThat(images().publishedExists(image.getStorageKey())).isTrue();
        }
    }
}
