package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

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

class PostProductVariantsIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/products/{productId}/variants";

    @Autowired
    public PostProductVariantsIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User createAdmin() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build());
    }

    private Product createProduct(String... labels) {
        return getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                .variants(Arrays.stream(labels)
                        .map(label -> ProductVariantFactoryOptions.builder().label(label).build()).toList())
                .build());
    }

    private List<ProductVariant> variantsOf(Product product) {
        return getTestFixture().getProductFactory().findVariants(product.getId());
    }

    @Nested
    class WithAdminJwt {

        @Test
        void validBody_returns201AndAddsItLast() {
            Product product = createProduct("200g", "500g");

            String id = spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("label", " 1 kg ", "unitSize", "1", "unitSizeUom", "KG", "price", 32.5,
                            "wholesalePrice", "20"))
                    .when().post(ENDPOINT, product.getId())
                    .then()
                    .statusCode(201)
                    .contentType("application/json")
                    .body(matchesJsonSchemaInClasspath("schemas/variant.json"))
                    .body("label", equalTo("1 kg"))
                    .body("unitSize", equalTo("1.00"))
                    .body("unitSizeUom", equalTo("KG"))
                    .body("price", equalTo("32.50"))
                    .body("wholesalePrice", equalTo("20.00"))
                    .body("sortOrder", equalTo(2))
                    .body("active", equalTo(true))
                    .extract().path("id");

            List<ProductVariant> variants = variantsOf(product);
            assertThat(variants).extracting(ProductVariant::getLabel).containsExactly("200g", "500g", "1 kg");
            ProductVariant added = variants.get(2);
            assertThat(added.getId()).isEqualTo(UUID.fromString(id));
            assertThat(added.getUnitSizeUom()).isEqualTo(UnitOfMeasure.KG);
            assertThat(added.getPrice()).isEqualByComparingTo(new BigDecimal("32.50"));
        }

        @Test
        void labelOnly_returns201WithoutPricesOrSize() {
            Product product = createProduct("Standard");

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("label", "Gift box"))
                    .when().post(ENDPOINT, product.getId())
                    .then()
                    .statusCode(201)
                    .body(matchesJsonSchemaInClasspath("schemas/variant.json"))
                    .body("unitSize", nullValue())
                    .body("price", nullValue())
                    .body("wholesalePrice", nullValue());
        }

        @Test
        void labelDifferingOnlyInCase_returns400OnLabel() {
            Product product = createProduct("Large");

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("label", "LARGE"))
                    .when().post(ENDPOINT, product.getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.label", notNullValue());

            assertThat(variantsOf(product)).hasSize(1);
        }

        @Test
        void sameLabelAsAnotherProductsVariant_isAllowed() {
            createProduct("Large");
            Product product = createProduct("Small");

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("label", "Large"))
                    .when().post(ENDPOINT, product.getId())
                    .then()
                    .statusCode(201);
        }

        @Test
        void fieldErrors_returns400WithEachField() {
            Product product = createProduct("Standard");

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("label", " ", "unitSize", "250", "price", "1.999", "wholesalePrice", "-1"))
                    .when().post(ENDPOINT, product.getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.label", notNullValue())
                    .body("errors.unitSizeUom", notNullValue())
                    .body("errors.price", notNullValue())
                    .body("errors.wholesalePrice", notNullValue());

            assertThat(variantsOf(product)).hasSize(1);
        }

        @Test
        void unknownUnit_returns400OnUnitSizeUom() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("label", "1 lb", "unitSize", "1", "unitSizeUom", "LB"))
                    .when().post(ENDPOINT, createProduct("Standard").getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.unitSizeUom", notNullValue());
        }

        @Test
        void productAtFiftyVariants_returns409() {
            List<ProductVariantFactoryOptions> fifty = new ArrayList<>();
            IntStream.range(0, ProductVariantService.MAX_VARIANTS)
                    .forEach(i -> fifty.add(ProductVariantFactoryOptions.builder().label("Size " + i).build()));
            Product product = getTestFixture().getProductFactory()
                    .create(ProductFactoryOptions.builder().variants(fifty).build());

            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("label", "One more"))
                    .when().post(ENDPOINT, product.getId())
                    .then()
                    .statusCode(409)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/conflict"));

            assertThat(variantsOf(product)).hasSize(50);
        }

        @Test
        void unknownProduct_returns404() {
            spec().withJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("label", "Standard"))
                    .when().post(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/not-found"));
        }

        @Test
        void withoutCsrf_returns403() {
            Product product = createProduct("Standard");

            spec().withJwt(createAdmin())
                    .build()
                    .body(Map.of("label", "Large"))
                    .when().post(ENDPOINT, product.getId())
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));

            assertThat(variantsOf(product)).hasSize(1);
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void validBody_returns201AndSaves() {
            Product product = createProduct("Standard");
            User editor = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().role(Role.EDITOR).build());

            spec().withJwt(editor).withCsrf()
                    .build()
                    .body(Map.of("label", "Large", "price", "9.00"))
                    .when().post(ENDPOINT, product.getId())
                    .then()
                    .statusCode(201)
                    .body(matchesJsonSchemaInClasspath("schemas/variant.json"));

            assertThat(variantsOf(product)).extracting(ProductVariant::getLabel).containsExactly("Standard", "Large");
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(createAdmin()).withCsrf()
                    .build()
                    .body(Map.of("label", "Large"))
                    .when().post(ENDPOINT, createProduct("Standard").getId())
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
                    .body(Map.of("label", "Large"))
                    .when().post(ENDPOINT, createProduct("Standard").getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            Product product = createProduct("Standard");

            spec().withCsrf()
                    .build()
                    .body(Map.of("label", "Large"))
                    .when().post(ENDPOINT, product.getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertThat(variantsOf(product)).hasSize(1);
        }
    }
}
