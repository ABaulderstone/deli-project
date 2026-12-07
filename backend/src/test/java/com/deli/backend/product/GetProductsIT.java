package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

    private Category category(String name) {
        return getTestFixture().getCategoryFactory().create(CategoryFactoryOptions.builder().name(name).build());
    }

    private void product(String name, String slug, Category category, boolean active) {
        getTestFixture().getProductFactory().create(ProductFactoryOptions.builder().name(name).slug(slug)
                .category(category).active(active).build());
    }

    private User editor() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.EDITOR).build());
    }

    @Nested
    class WithEditorJwt {

        @Test
        void noParams_returnsFirstPageOfEveryProductSortedBySortOrderThenName() {
            var products = getTestFixture().getProductFactory();
            products.create(ProductFactoryOptions.builder().name("Olives").slug("olives").sortOrder(2)
                    .variants(List.of(labelled("Small"), labelled("Large"), labelled("Jar"))).build());
            Category cheese = category("Cheese");
            products.create(ProductFactoryOptions.builder().name("Brie").slug("brie").sortOrder(1).category(cheese)
                    .build());
            // inactive products are part of the staff view
            products.create(ProductFactoryOptions.builder().name("Anchovies").slug("anchovies").sortOrder(2)
                    .active(false).build());

            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product-page.json"))
                    // fetching variants for the page must not repeat a product per variant
                    .body("content", hasSize(3))
                    .body("content.slug", contains("brie", "anchovies", "olives"))
                    .body("content[0].category.name", equalTo("Cheese"))
                    .body("content[1].active", equalTo(false))
                    .body("content[2].variants.label", contains("Small", "Large", "Jar"))
                    .body("page", equalTo(1))
                    .body("size", equalTo(20))
                    .body("totalElements", equalTo(3))
                    .body("totalPages", equalTo(1))
                    .body("previousPage", nullValue())
                    .body("nextPage", nullValue());
        }

        @Test
        void variantPrices_areTwoDecimalStrings() {
            getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                    .variants(List.of(ProductVariantFactoryOptions.builder().price(new BigDecimal("4.5"))
                            .wholesalePrice(new BigDecimal("2")).build()))
                    .build());

            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product-page.json"))
                    .body("content[0].variants[0].price", equalTo("4.50"))
                    .body("content[0].variants[0].wholesalePrice", equalTo("2.00"));
        }

        @Test
        void noProducts_returnsAnEmptyPage() {
            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product-page.json"))
                    .body("content", empty())
                    .body("totalElements", equalTo(0))
                    .body("totalPages", equalTo(0));
        }

        @Test
        void q_matchesNameIgnoringCase() {
            Category deli = category("Deli");
            product("Brie de Meaux", "brie-de-meaux", deli, true);
            product("Olives", "olives", deli, true);

            spec().withJwt(editor())
                    .build()
                    .queryParam("q", "BRIE")
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product-page.json"))
                    .body("content.name", contains("Brie de Meaux"))
                    .body("totalElements", equalTo(1));
        }

        @Test
        void q_matchesCategoryName() {
            product("Brie", "brie", category("Cheese"), true);
            product("Olives", "olives", category("Antipasti"), true);

            spec().withJwt(editor())
                    .build()
                    .queryParam("q", "chee")
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("content.name", contains("Brie"));
        }

        @Test
        void q_withoutAccents_findsAccentedNameThroughTheSlug() {
            Category cheese = category("Cheese");
            product("Comté", "comte", cheese, true);
            product("Crème fraîche", "creme-fraiche", cheese, true);
            product("Brie", "brie", cheese, true);

            spec().withJwt(editor())
                    .build()
                    .queryParam("q", "creme fraiche")
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("content.name", contains("Crème fraîche"));

            spec().withJwt(editor())
                    .build()
                    .queryParam("q", "comte")
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("content.name", contains("Comté"));
        }

        @Test
        void q_likeWildcardsAreLiteral() {
            Category deli = category("Deli");
            product("Brie", "brie", deli, true);
            product("Olives", "olives", deli, true);

            spec().withJwt(editor())
                    .build()
                    .queryParam("q", "%")
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("content", empty());
        }

        @Test
        void blankQ_returnsEveryProduct() {
            Category deli = category("Deli");
            product("Brie", "brie", deli, true);
            product("Olives", "olives", deli, false);

            spec().withJwt(editor())
                    .build()
                    .queryParam("q", "   ")
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("totalElements", equalTo(2));
        }

        @Test
        void categoryId_repeated_returnsProductsInAnyOfThem() {
            Category cheese = category("Cheese");
            Category olives = category("Olives");
            product("Brie", "brie", cheese, true);
            product("Kalamata", "kalamata", olives, true);
            product("Salami", "salami", category("Charcuterie"), true);

            spec().withJwt(editor())
                    .build()
                    .queryParam("categoryId", cheese.getId(), olives.getId())
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("content.name", contains("Brie", "Kalamata"));
        }

        @Test
        void active_false_returnsOnlyInactiveProducts() {
            Category deli = category("Deli");
            product("Brie", "brie", deli, true);
            product("Truffle Salt", "truffle-salt", deli, false);

            spec().withJwt(editor())
                    .build()
                    .queryParam("active", false)
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("content.name", contains("Truffle Salt"));
        }

        @Test
        void filters_combineWithAnd() {
            Category cheese = category("Cheese");
            product("Brie", "brie", cheese, true);
            product("Blue Brie", "blue-brie", cheese, false);
            product("Brie Crackers", "brie-crackers", category("Pantry"), true);

            spec().withJwt(editor())
                    .build()
                    .queryParam("q", "brie")
                    .queryParam("categoryId", cheese.getId())
                    .queryParam("active", true)
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("content.name", contains("Brie"));
        }

        @Test
        void pageAndSize_returnThatSliceWithTotals_pagesCountFromOne() {
            Category deli = category("Deli");
            for (String name : List.of("A", "B", "C", "D", "E")) {
                product(name, name.toLowerCase(), deli, true);
            }

            spec().withJwt(editor())
                    .build()
                    .queryParam("page", 2)
                    .queryParam("size", 2)
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product-page.json"))
                    .body("content.name", contains("C", "D"))
                    .body("page", equalTo(2))
                    .body("size", equalTo(2))
                    .body("totalElements", equalTo(5))
                    .body("totalPages", equalTo(3))
                    .body("previousPage", equalTo(1))
                    .body("nextPage", equalTo(3));
        }

        @Test
        void pagePastTheEnd_returnsNoContentButTheTotals() {
            product("Brie", "brie", category("Cheese"), true);

            spec().withJwt(editor())
                    .build()
                    .queryParam("page", 4)
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product-page.json"))
                    .body("content", empty())
                    .body("page", equalTo(4))
                    .body("totalElements", equalTo(1))
                    .body("totalPages", equalTo(1))
                    // back to the last page that has products
                    .body("previousPage", equalTo(1))
                    .body("nextPage", nullValue());
        }

        @ParameterizedTest
        @CsvSource({ "size, 0", "size, 101", "page, 0", "page, two", "categoryId, not-a-uuid", "active, maybe" })
        void invalidParam_returns400OnThatParam(String name, String value) {
            spec().withJwt(editor())
                    .build()
                    .queryParam(name, value)
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .contentType("application/problem+json")
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("type", endsWith("/problems/validation-error"))
                    .body("errors", hasKey(name));
        }

        @Test
        void malformedValue_getsAShortMessage() {
            spec().withJwt(editor())
                    .build()
                    .queryParam("page", "two")
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body("errors.page", contains("is not a valid value"));
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(editor())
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
