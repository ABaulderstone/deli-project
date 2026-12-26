package com.deli.backend.dashboard;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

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
import com.deli.backend.common.factory.product.ProductImageFactoryOptions;
import com.deli.backend.common.factory.product.ProductVariantFactoryOptions;
import com.deli.backend.common.factory.enquiry.EnquiryFactoryOptions;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.enquiry.entities.EnquiryStatus;
import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;
import com.deli.backend.user.entities.User;

class GetDashboardSummaryIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/dashboard/summary";

    @Autowired
    public GetDashboardSummaryIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User editor() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.EDITOR).build());
    }

    private static ProductVariantFactoryOptions priced() {
        return ProductVariantFactoryOptions.builder().build();
    }

    private static ProductVariantFactoryOptions unpriced(boolean active) {
        return ProductVariantFactoryOptions.builder().unpriced().active(active).build();
    }

    private Product product(Category category, String name, String description, boolean active,
            List<ProductVariantFactoryOptions> variants) {
        return getTestFixture().getProductFactory().create(ProductFactoryOptions.builder().category(category)
                .name(name).description(description).active(active).variants(variants).build());
    }

    private void withImage(Product product) {
        getTestFixture().getProductImageFactory().create(ProductImageFactoryOptions.builder().product(product).build());
    }

    @Nested
    class WithEditorJwt {

        @Test
        void returnsCountsAndActiveProductsThatNeedAttention() {
            Category cheese = getTestFixture().getCategoryFactory()
                    .create(CategoryFactoryOptions.builder().name("Cheese").build());
            getTestFixture().getCategoryFactory()
                    .create(CategoryFactoryOptions.builder().name("Seasonal").active(false).build());

            // complete: in no list
            withImage(product(cheese, "Brie", "Soft and creamy", true, List.of(priced())));
            // an unpriced variant that's inactive doesn't count
            withImage(product(cheese, "Comté", "Nutty", true, List.of(priced(), unpriced(false))));
            // missing everything
            product(cheese, "Anchovies", null, true, List.of(priced(), unpriced(true)));
            // a blank description counts as none
            withImage(product(cheese, "Olives", "  ", true, List.of(priced())));
            // inactive: counted, but in no list
            product(cheese, "Truffle Salt", null, false, List.of(unpriced(true)));

            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/dashboard-summary.json"))
                    .body("products.active", equalTo(4))
                    .body("products.inactive", equalTo(1))
                    .body("categories.active", equalTo(1))
                    .body("categories.inactive", equalTo(1))
                    .body("withoutImage.count", equalTo(1))
                    .body("withoutImage.products.name", contains("Anchovies"))
                    .body("withoutDescription.count", equalTo(2))
                    .body("withoutDescription.products.name", contains("Anchovies", "Olives"))
                    .body("withoutPrices.count", equalTo(1))
                    .body("withoutPrices.products.name", contains("Anchovies"));
        }

        @Test
        void longAttentionList_countsAllAndNamesTheFirstTenByName() {
            Category category = getTestFixture().getCategoryFactory().create();
            IntStream.rangeClosed(1, 12).forEach(i -> product(category, "Product %02d".formatted(i), "Described",
                    true, List.of(priced())));

            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/dashboard-summary.json"))
                    .body("withoutImage.count", equalTo(12))
                    .body("withoutImage.products", hasSize(10))
                    .body("withoutImage.products[0].name", equalTo("Product 01"))
                    .body("withoutImage.products[9].name", equalTo("Product 10"));
        }

        @Test
        void recentlyChanged_isTheFiveLatestNewestFirst() {
            Category category = getTestFixture().getCategoryFactory().create();
            Instant base = Instant.parse("2026-06-01T09:00:00Z");
            for (int day = 1; day <= 6; day++) {
                getTestFixture().getProductFactory().create(ProductFactoryOptions.builder().category(category)
                        .name("Day " + day).active(day != 6).updatedAt(base.plus(day, ChronoUnit.DAYS)).build());
            }

            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/dashboard-summary.json"))
                    .body("recentlyChanged.name", contains("Day 6", "Day 5", "Day 4", "Day 3", "Day 2"))
                    .body("recentlyChanged[0].active", equalTo(false))
                    .body("recentlyChanged[0].updatedAt", equalTo("2026-06-07T09:00:00Z"));
        }

        @Test
        void variantEdit_movesTheProductToTheTopOfRecentlyChanged() {
            Category category = getTestFixture().getCategoryFactory().create();
            Instant longAgo = Instant.parse("2026-01-01T00:00:00Z");
            Product older = getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                    .category(category).name("Older").updatedAt(longAgo).build());
            getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                    .category(category).name("Newer").updatedAt(longAgo.plus(1, ChronoUnit.DAYS)).build());
            User editor = editor();

            spec().withJwt(editor).withCsrf()
                    .build()
                    .body(Map.of("label", "Renamed", "active", true))
                    .when().put("/products/{id}/variants/{variantId}", older.getId(),
                            getTestFixture().getProductFactory().findVariants(older.getId()).get(0).getId())
                    .then()
                    .statusCode(200);

            spec().withJwt(editor)
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("recentlyChanged.name", contains("Older", "Newer"));
        }

        @Test
        void emptyCatalog_returnsZeros() {
            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/dashboard-summary.json"))
                    .body("products.active", equalTo(0))
                    .body("products.inactive", equalTo(0))
                    .body("categories.active", equalTo(0))
                    .body("withoutImage.count", equalTo(0))
                    .body("withoutImage.products", empty())
                    .body("recentlyChanged", empty())
                    .body("newEnquiries", equalTo(0));
        }

        @Test
        void newEnquiries_countsNewOnes_includingThoseStillOnTheQueue() {
            var enquiries = getTestFixture().getEnquiryFactory();
            enquiries.clearQueues();
            enquiries.create();
            enquiries.create(EnquiryFactoryOptions.builder().status(EnquiryStatus.REPLIED).build());
            enquiries.enqueue(enquiries.message());

            spec().withJwt(editor())
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/dashboard-summary.json"))
                    .body("newEnquiries", equalTo(2));
        }
    }

    @Nested
    class WithNonStaffJwt {

        @Test
        void returns403() {
            spec().withJwtForRole("CUSTOMER")
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/access-denied"));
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
