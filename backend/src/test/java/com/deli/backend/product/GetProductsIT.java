package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

import java.math.BigDecimal;
import java.util.List;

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
import com.deli.backend.user.entities.User;

class GetProductsIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/products";

    @Autowired
    public GetProductsIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private static ProductVariantFactoryOptions labelled(String label) {
        return ProductVariantFactoryOptions.builder().label(label).build();
    }

    @Nested
    class WithEditorJwt {

        @Test
        void returns200SortedBySortOrderThenNameWithVariantsInOrder() {
            User editor = getTestFixture().getUserFactory()
                    .create(UserFactoryOptions.builder().role(Role.EDITOR).build());
            var products = getTestFixture().getProductFactory();
            products.create(ProductFactoryOptions.builder().name("Olives").slug("olives").sortOrder(2)
                    .variants(List.of(labelled("Small"), labelled("Large"), labelled("Jar"))).build());
            Category cheese = getTestFixture().getCategoryFactory()
                    .create(CategoryFactoryOptions.builder().name("Cheese").build());
            products.create(ProductFactoryOptions.builder().name("Brie").slug("brie").sortOrder(1).category(cheese)
                    .build());
            // inactive products are part of the staff view
            products.create(ProductFactoryOptions.builder().name("Anchovies").slug("anchovies").sortOrder(2)
                    .active(false).build());

            spec().withJwt(editor)
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product-list.json"))
                    // fetching variants in the same query must not repeat a product per variant
                    .body("$", hasSize(3))
                    .body("slug", contains("brie", "anchovies", "olives"))
                    .body("[0].category.name", equalTo("Cheese"))
                    .body("[1].active", equalTo(false))
                    .body("[2].variants.label", contains("Small", "Large", "Jar"));
        }

        @Test
        void variantPrices_areTwoDecimalStrings() {
            getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                    .variants(List.of(ProductVariantFactoryOptions.builder().price(new BigDecimal("4.5"))
                            .wholesalePrice(new BigDecimal("2")).build()))
                    .build());

            spec().withJwt(getTestFixture().getUserFactory().create())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product-list.json"))
                    .body("[0].variants[0].price", equalTo("4.50"))
                    .body("[0].variants[0].wholesalePrice", equalTo("2.00"));
        }

        @Test
        void noProducts_returnsEmptyList() {
            spec().withJwt(getTestFixture().getUserFactory().create())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product-list.json"))
                    .body("$", empty());
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(getTestFixture().getUserFactory().create())
                    .build()
                    .when().get(ENDPOINT)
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
                    .when().get(ENDPOINT)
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
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
