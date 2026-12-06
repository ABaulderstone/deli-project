package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;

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
import com.deli.backend.common.factory.product.ProductImageFactoryOptions;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.ProductImage;
import com.deli.backend.user.entities.User;

class PatchProductImageIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/products/{id}/image";

    private final ProductImageRepository imageRepository;

    @Autowired
    public PatchProductImageIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository, ProductImageRepository imageRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.imageRepository = imageRepository;
    }

    private User createUser(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    private ProductImage createImage(String altText) {
        return getTestFixture().getProductImageFactory()
                .create(ProductImageFactoryOptions.builder().altText(altText).build());
    }

    private String storedAltText(ProductImage image) {
        return imageRepository.findById(image.getId()).orElseThrow().getAltText();
    }

    @Nested
    class WithAdminJwt {

        @Test
        void newAltText_returns200AndKeepsTheFile() {
            ProductImage image = createImage(null);

            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(Map.of("altText", " Sliced   prosciutto "))
                    .when().patch(ENDPOINT, image.getProduct().getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"))
                    .body("image.altText", equalTo("Sliced prosciutto"))
                    .body("image.url", endsWith(image.getStorageKey()));

            assertThat(storedAltText(image)).isEqualTo("Sliced prosciutto");
        }

        @Test
        void blankAltText_clearsIt() {
            ProductImage image = createImage("Old text");

            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(Map.of("altText", "   "))
                    .when().patch(ENDPOINT, image.getProduct().getId())
                    .then()
                    .statusCode(200)
                    .body("image.altText", nullValue());

            assertThat(storedAltText(image)).isNull();
        }

        @Test
        void invalidAltText_returns400() {
            ProductImage image = createImage("Kept");

            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(Map.of("altText", "x".repeat(256)))
                    .when().patch(ENDPOINT, image.getProduct().getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("altText"));

            assertThat(storedAltText(image)).isEqualTo("Kept");
        }

        @Test
        void missingAltText_returns400() {
            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(Map.of())
                    .when().patch(ENDPOINT, createImage(null).getProduct().getId())
                    .then()
                    .statusCode(400)
                    .body("errors", hasKey("altText"));
        }

        @Test
        void productWithoutImage_returns404() {
            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(Map.of("altText", "Anything"))
                    .when().patch(ENDPOINT, getTestFixture().getProductFactory().create().getId())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("detail", endsWith("has no image"));
        }

        @Test
        void unknownProduct_returns404() {
            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(Map.of("altText", "Anything"))
                    .when().patch(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .body("type", endsWith("/problems/not-found"));
        }

        @Test
        void withoutCsrf_returns403() {
            ProductImage image = createImage("Kept");

            spec().withJwt(createUser(Role.ADMIN))
                    .build()
                    .body(Map.of("altText", "Changed"))
                    .when().patch(ENDPOINT, image.getProduct().getId())
                    .then()
                    .statusCode(403)
                    .body("type", endsWith("/problems/csrf-token-invalid"));

            assertThat(storedAltText(image)).isEqualTo("Kept");
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void newAltText_returns200AndSavesIt() {
            ProductImage image = createImage(null);

            spec().withJwt(createUser(Role.EDITOR)).withCsrf()
                    .build()
                    .body(Map.of("altText", "Green olives"))
                    .when().patch(ENDPOINT, image.getProduct().getId())
                    .then()
                    .statusCode(200);

            assertThat(storedAltText(image)).isEqualTo("Green olives");
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(Map.of("altText", "x"))
                    .when().patch(ENDPOINT, createImage(null).getProduct().getId())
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
                    .body(Map.of("altText", "x"))
                    .when().patch(ENDPOINT, createImage(null).getProduct().getId())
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
                    .body(Map.of("altText", "x"))
                    .when().patch(ENDPOINT, createImage(null).getProduct().getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
