package com.deli.backend.storefront;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.TestImages;
import com.deli.backend.common.factory.product.CategoryFactoryOptions;
import com.deli.backend.common.factory.product.ProductImageFactoryOptions;
import com.deli.backend.common.factory.product.ProductFactoryOptions;
import com.deli.backend.common.factory.product.ProductVariantFactoryOptions;
import com.deli.backend.common.factory.shop.SiteBannerFactoryOptions;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductImage;
import com.deli.backend.product.entities.UnitOfMeasure;
import com.deli.backend.shop.entities.BannerLinkType;

import io.restassured.response.Response;

class GetPublicCatalogIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/public/catalog";

    @Autowired
    public GetPublicCatalogIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private Category category(String name, int sortOrder, boolean active) {
        return getTestFixture().getCategoryFactory().create(CategoryFactoryOptions.builder()
                .name(name).slug(name.toLowerCase().replace(' ', '-')).sortOrder(sortOrder).active(active).build());
    }

    private static ProductVariantFactoryOptions variant(String label) {
        return ProductVariantFactoryOptions.builder().label(label).build();
    }

    private Product product(Category category, String name, int sortOrder, boolean active,
            List<ProductVariantFactoryOptions> variants) {
        return getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                .category(category).name(name).slug(name.toLowerCase().replace(' ', '-'))
                .sortOrder(sortOrder).active(active).variants(variants).build());
    }

    private Product product(Category category, String name) {
        return product(category, name, 0, true, List.of(variant("Standard")));
    }

    private Response getAnonymously() {
        return spec().build().when().get(ENDPOINT);
    }

    @Nested
    class Anonymous {

        @Test
        void noProducts_returns200WithNoCategories() {
            category("Cheese", 0, true); // empty, so hidden

            getAnonymously()
                    .then()
                    .statusCode(200)
                    .contentType("application/json")
                    .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"))
                    .body("categories", hasSize(0));
        }

        @Test
        void returnsCategoriesProductsAndVariantsNestedInDisplayOrder() {
            Category olives = category("Olives", 2, true);
            Category cheese = category("Cheese", 1, true);
            Category antipasti = category("Antipasti", 2, true); // same sort order as Olives: name decides
            getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                    .category(cheese).name("Brie").slug("brie").description("Soft and creamy").sortOrder(1)
                    .variants(List.of(
                            ProductVariantFactoryOptions.builder().label("200 g")
                                    .unitSize(new BigDecimal("200"), UnitOfMeasure.G).build(),
                            variant("Whole wheel")))
                    .build());
            product(cheese, "Comte", 0, true, List.of(variant("Standard")));
            product(olives, "Kalamata");
            product(antipasti, "Artichokes");

            getAnonymously()
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"))
                    .body("categories.slug", equalTo(List.of("cheese", "antipasti", "olives")))
                    .body("categories[0].name", equalTo("Cheese"))
                    .body("categories[0].sortOrder", equalTo(1))
                    .body("categories[0].products.slug", equalTo(List.of("comte", "brie")))
                    .body("categories[0].products[1].description", equalTo("Soft and creamy"))
                    .body("categories[0].products[1].variants.label", equalTo(List.of("200 g", "Whole wheel")))
                    .body("categories[0].products[1].variants[0].unitSize", equalTo("200.00"))
                    .body("categories[0].products[1].variants[0].unitSizeUom", equalTo("G"))
                    .body("categories[0].products[1].variants[1].unitSize", nullValue())
                    .body("categories[0].products[0].description", nullValue());
        }

        @Test
        void neverIncludesPricesIdsOrStaffFields() {
            Category cheese = category("Cheese", 0, true);
            Product brie = getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                    .category(cheese).name("Brie").slug("brie")
                    .variants(List.of(ProductVariantFactoryOptions.builder().label("Standard")
                            .price(new BigDecimal("1234.56")).wholesalePrice(new BigDecimal("9876.54")).build()))
                    .build());

            String body = getAnonymously()
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"))
                    .extract().asString();

            assertThat(body)
                    .contains("\"brie\"")
                    .doesNotContain("1234.56", "9876.54")
                    .doesNotContainIgnoringCase("price")
                    .doesNotContainIgnoringCase("wholesale")
                    .doesNotContain(brie.getId().toString(), cheese.getId().toString())
                    .doesNotContain("\"id\"", "\"active\"", "\"createdAt\"");
        }

        @Test
        void productImage_hasAnAnonymousUrlAndAltTextFallingBackToTheName() {
            Category cheese = category("Cheese", 0, true);
            Product brie = product(cheese, "Brie");
            Product comte = product(cheese, "Comte");
            product(cheese, "Edam"); // no image
            ProductImage brieImage = getTestFixture().getProductImageFactory().create(
                    ProductImageFactoryOptions.builder().product(brie).altText("A wedge of brie").build());
            getTestFixture().getProductImageFactory().create(ProductImageFactoryOptions.builder().product(comte).build());

            Response response = getAnonymously();

            response.then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"))
                    .body("categories[0].products.slug", equalTo(List.of("brie", "comte", "edam")))
                    .body("categories[0].products[0].images", hasSize(1))
                    .body("categories[0].products[0].images[0].alt", equalTo("A wedge of brie"))
                    .body("categories[0].products[0].images[0].sortOrder", equalTo(0))
                    .body("categories[0].products[1].images[0].alt", equalTo("Comte"))
                    .body("categories[0].products[2].images", hasSize(0));
            String url = response.path("categories[0].products[0].images[0].url");
            assertThat(url).endsWith("/product-images/" + brieImage.getStorageKey());
            assertThat(TestImages.get(url).statusCode()).isEqualTo(200);
        }

        @Test
        void productWithImageAndSeveralVariants_appearsOnceWithOneImage() {
            Category cheese = category("Cheese", 0, true);
            Product brie = product(cheese, "Brie", 0, true, List.of(variant("Small"), variant("Large")));
            getTestFixture().getProductImageFactory().create(ProductImageFactoryOptions.builder().product(brie).build());

            getAnonymously()
                    .then()
                    .statusCode(200)
                    .body("categories[0].products", hasSize(1))
                    .body("categories[0].products[0].variants", hasSize(2))
                    .body("categories[0].products[0].images", hasSize(1));
        }

        @Test
        void inactiveVariant_isLeftOut() {
            product(category("Cheese", 0, true), "Brie", 0, true, List.of(variant("Small"),
                    ProductVariantFactoryOptions.builder().label("Large").active(false).build()));

            getAnonymously()
                    .then()
                    .statusCode(200)
                    .body("categories[0].products[0].variants.label", equalTo(List.of("Small")));
        }

        @Test
        void inactiveProduct_isLeftOut_andItsCategoryIfNothingElseIsVisible() {
            Category cheese = category("Cheese", 0, true);
            Category olives = category("Olives", 1, true);
            product(cheese, "Brie");
            product(cheese, "Comte", 0, false, List.of(variant("Standard")));
            product(olives, "Kalamata", 0, false, List.of(variant("Standard")));

            getAnonymously()
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"))
                    .body("categories.slug", equalTo(List.of("cheese")))
                    .body("categories[0].products.slug", equalTo(List.of("brie")));
        }

        @Test
        void productWhoseVariantsAreAllInactive_isLeftOut() {
            // the API keeps one active variant per product, but older or seeded data might not
            Category cheese = category("Cheese", 0, true);
            product(cheese, "Brie");
            product(cheese, "Comte", 0, true,
                    List.of(ProductVariantFactoryOptions.builder().label("Standard").active(false).build()));

            getAnonymously()
                    .then()
                    .statusCode(200)
                    .body("categories[0].products.slug", equalTo(List.of("brie")));
        }

        @Test
        void inactiveCategory_isLeftOutWithItsProducts() {
            product(category("Cheese", 0, true), "Brie");
            product(category("Seasonal", 1, false), "Panettone");

            getAnonymously()
                    .then()
                    .statusCode(200)
                    .body("categories.slug", equalTo(List.of("cheese")));
        }

        @Test
        void isCacheableForAMinute() {
            product(category("Cheese", 0, true), "Brie");

            getAnonymously()
                    .then()
                    .statusCode(200)
                    .header("Cache-Control", "max-age=60, public")
                    // Spring Security's no-cache defaults must not be added on top, or a CDN won't cache
                    .header("Pragma", nullValue())
                    .header("Expires", nullValue())
                    .header("ETag", notNullValue());
        }

        @Test
        void matchingIfNoneMatch_returns304WithoutBody() {
            product(category("Cheese", 0, true), "Brie");
            String etag = getAnonymously().then().statusCode(200).extract().header("ETag");

            spec().build()
                    .header("If-None-Match", etag)
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(304)
                    .body(emptyString());
        }

        @Test
        void etagChangesWhenTheCatalogChanges() {
            Category cheese = category("Cheese", 0, true);
            product(cheese, "Brie");
            String before = getAnonymously().then().extract().header("ETag");
            product(cheese, "Comte");

            spec().build()
                    .header("If-None-Match", before)
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("categories[0].products", hasSize(2));
        }

        @Test
        void hoursNeverSaved_areTheDefaultWeek() {
            getAnonymously()
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"))
                    .body("hours", hasSize(7))
                    .body("hours[0].opens", nullValue())
                    .body("hours[2].opens", equalTo("09:00"))
                    .body("hours[5].closes", equalTo("13:00"))
                    .body("hours[6].closes", nullValue());
        }

        @Test
        void savedHours_areTheWeekMondayFirstWithClosedDaysNull() {
            getTestFixture().getOpeningHoursFactory().createWeek(); // Sunday closed, the rest 08:00–18:00

            getAnonymously()
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"))
                    .body("hours.day", equalTo(List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY",
                            "SATURDAY", "SUNDAY")))
                    .body("hours[0].opens", equalTo("08:00"))
                    .body("hours[0].closes", equalTo("18:00"))
                    .body("hours[6].opens", nullValue())
                    .body("hours[6].closes", nullValue());
        }

        @Test
        void etagChangesWhenTheHoursChange() {
            String before = getAnonymously().then().extract().header("ETag");
            getTestFixture().getOpeningHoursFactory().createWeek();

            spec().build()
                    .header("If-None-Match", before)
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("hours[0].opens", equalTo("08:00"));
        }

        @Test
        void bannerOff_isNull() {
            getTestFixture().getSiteBannerFactory().create(SiteBannerFactoryOptions.builder().enabled(false).build());

            getAnonymously()
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"))
                    .body("banner", nullValue());
        }

        @Test
        void bannerOn_hasItsTextAndAProductLinkBySlug() {
            Category cheese = category("Cheese", 0, true);
            Product brie = product(cheese, "Brie");
            getTestFixture().getSiteBannerFactory().create(SiteBannerFactoryOptions.builder()
                    .text("Brie of the week").link(BannerLinkType.PRODUCT, brie.getId()).build());

            String body = getAnonymously()
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"))
                    .body("banner.text", equalTo("Brie of the week"))
                    .body("banner.link.type", equalTo("PRODUCT"))
                    .body("banner.link.slug", equalTo("brie"))
                    .body("banner.startsAt", nullValue())
                    .extract().asString();

            assertThat(body).doesNotContain(brie.getId().toString());
        }

        @Test
        void bannerThatHasEnded_isNull() {
            Instant now = Instant.now();
            getTestFixture().getSiteBannerFactory().create(SiteBannerFactoryOptions.builder()
                    .window(now.minus(Duration.ofDays(7)), now.minus(Duration.ofMinutes(1))).build());

            getAnonymously().then().statusCode(200).body("banner", nullValue());
        }

        @Test
        void bannerStartingLater_isIncludedWithItsDates() {
            Instant start = Instant.now().plus(Duration.ofDays(2)).truncatedTo(ChronoUnit.SECONDS);
            getTestFixture().getSiteBannerFactory().create(SiteBannerFactoryOptions.builder()
                    .text("Christmas hours").window(start, start.plus(Duration.ofDays(5))).build());

            getAnonymously()
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"))
                    .body("banner.text", equalTo("Christmas hours"))
                    .body("banner.startsAt", equalTo(start.toString()));
        }

        @Test
        void bannerLinkingToAnInactiveProductOrCategory_hasNoLink() {
            Category cheese = category("Cheese", 0, true);
            Product hidden = product(cheese, "Truffle Salt", 0, false, List.of(variant("Jar")));
            getTestFixture().getSiteBannerFactory().create(SiteBannerFactoryOptions.builder()
                    .link(BannerLinkType.PRODUCT, hidden.getId()).build());

            getAnonymously()
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"))
                    .body("banner.text", notNullValue())
                    .body("banner.link", nullValue());
        }

        @Test
        void bannerLinkingToTheHours_hasNoSlug() {
            getTestFixture().getSiteBannerFactory().create(SiteBannerFactoryOptions.builder()
                    .link(BannerLinkType.HOURS, null).build());

            getAnonymously()
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"))
                    .body("banner.link.type", equalTo("HOURS"))
                    .body("banner.link.slug", nullValue());
        }
    }

    @Nested
    class WithStaffJwt {

        // staff get exactly the same public view: being signed in never adds anything
        @Test
        void returnsTheSameCatalog() {
            product(category("Cheese", 0, true), "Brie");
            String anonymous = getAnonymously().then().extract().asString();

            String asAdmin = spec()
                    .withJwt(getTestFixture().getUserFactory()
                            .create(UserFactoryOptions.builder().role(Role.ADMIN).build()))
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"))
                    .extract().asString();

            assertThat(asAdmin).isEqualTo(anonymous);
        }
    }

    @Nested
    class WithInvalidJwt {

        // a stale or broken cookie in the build's environment mustn't break a public read
        @Test
        void stillReturns200() {
            spec().withInvalidJwt()
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"));
        }
    }
}
