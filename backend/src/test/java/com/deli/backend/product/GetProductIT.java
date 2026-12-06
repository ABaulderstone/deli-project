package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.TestImages;
import com.deli.backend.common.factory.product.ProductFactoryOptions;
import com.deli.backend.common.factory.product.ProductImageFactoryOptions;
import com.deli.backend.common.factory.product.ProductVariantFactoryOptions;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductImage;
import com.deli.backend.product.entities.UnitOfMeasure;

class GetProductIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/products/{id}";

    @Autowired
    public GetProductIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private Product createProduct() {
        return getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                .name("Prosciutto").slug("prosciutto").description("Aged 18 months")
                .variants(List.of(
                        ProductVariantFactoryOptions.builder().label("100g").unitSize(new BigDecimal("100"),
                                UnitOfMeasure.G).price(new BigDecimal("6.5")).wholesalePrice(new BigDecimal("3"))
                                .build(),
                        ProductVariantFactoryOptions.builder().label("Whole leg").build()))
                .build());
    }

    @Nested
    class WithValidJwt {

        @Test
        void existingProduct_returns200WithVariants() {
            Product product = createProduct();

            spec().withJwt(getTestFixture().getUserFactory().create())
                    .build()
                    .when().get(ENDPOINT, product.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"))
                    .body("id", equalTo(product.getId().toString()))
                    .body("category.id", equalTo(product.getCategory().getId().toString()))
                    .body("category.name", equalTo(product.getCategory().getName()))
                    .body("category.active", equalTo(true))
                    .body("name", equalTo("Prosciutto"))
                    .body("description", equalTo("Aged 18 months"))
                    .body("variants.label", contains("100g", "Whole leg"))
                    .body("variants[0].unitSize", equalTo("100.00"))
                    .body("variants[0].unitSizeUom", equalTo("G"))
                    .body("variants[0].price", equalTo("6.50"))
                    .body("variants[0].wholesalePrice", equalTo("3.00"))
                    .body("image", nullValue());
        }

        @Test
        void productWithImage_includesItsPublicUrlAndAltText() {
            ProductImage image = getTestFixture().getProductImageFactory()
                    .create(ProductImageFactoryOptions.builder().altText("Sliced prosciutto").build());

            String url = spec().withJwt(getTestFixture().getUserFactory().create())
                    .build()
                    .when().get(ENDPOINT, image.getProduct().getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"))
                    .body("image.altText", equalTo("Sliced prosciutto"))
                    .extract().path("image.url");

            assertThat(url).isEqualTo("http://127.0.0.1:10000/devstoreaccount1/product-images/" + image.getStorageKey());
            assertThat(TestImages.get(url).statusCode()).isEqualTo(200);
        }

        @Test
        void unknownId_returns404() {
            spec().withJwt(getTestFixture().getUserFactory().create())
                    .build()
                    .when().get(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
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
            spec().withExpiredJwt(getTestFixture().getUserFactory().create())
                    .build()
                    .when().get(ENDPOINT, createProduct().getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithInvalidJwt {

        @Test
        void returns401() {
            spec().withInvalidJwt()
                    .build()
                    .when().get(ENDPOINT, createProduct().getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec()
                    .build()
                    .when().get(ENDPOINT, createProduct().getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
