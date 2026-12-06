package com.deli.backend.config.seeder;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;

import java.awt.image.BufferedImage;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.transaction.support.TransactionTemplate;

import com.deli.backend.auth.JwtService;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.TestImages;
import com.deli.backend.product.CategoryRepository;
import com.deli.backend.product.CategoryService;
import com.deli.backend.product.ProductImageService;
import com.deli.backend.product.ProductRepository;
import com.deli.backend.product.ProductService;
import com.deli.backend.product.ProductVariantService;

/**
 * The dev seeders are {@code @Profile("dev")}, so they're built by hand here from the real
 * services. Seeding through the services means every sample item passes the API's validation;
 * this test fails if one doesn't. It also checks the edge cases land as intended, using
 * {@code /public/catalog} on realistic data. Images go through the real upload to Azurite.
 */
class DevCatalogSeederIT extends IntegrationTestSuite {

    private final CategoryRepository categoryRepo;
    private final ProductRepository productRepo;
    private final DevCatalogSeeder seeder;

    @Autowired
    public DevCatalogSeederIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            CategoryRepository categoryRepo, ProductRepository productRepo, CategoryService categoryService,
            ProductService productService, ProductVariantService variantService, ProductImageService imageService,
            TransactionTemplate transactionTemplate) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.categoryRepo = categoryRepo;
        this.productRepo = productRepo;
        this.seeder = new DevCatalogSeeder(categoryRepo, productRepo, new CategorySeeder(categoryService),
                new ProductSeeder(productService, variantService), new ProductImageSeeder(imageService),
                transactionTemplate);
    }

    @Test
    void emptyCatalog_isSeededWithItsEdgeCases() {
        seeder.run();

        assertThat(categoryRepo.count()).isEqualTo(7);
        assertThat(productRepo.count()).isEqualTo(18);

        spec().build()
                .when().get("/public/catalog")
                .then()
                .statusCode(200)
                .body(matchesJsonSchemaInClasspath("schemas/public-catalog.json"))
                // "Seasonal" is inactive and "Gift Hampers" is empty: both hidden
                .body("categories.slug",
                        equalTo(List.of("cheese", "charcuterie", "olives-antipasti", "bread-bakery", "pantry")))
                // "Truffle Salt" is inactive
                .body("categories.find { it.slug == 'pantry' }.products.slug", not(hasItem("truffle-salt")))
                // Brie's "Whole wheel" is an inactive variant
                .body("categories[0].products.find { it.slug == 'brie-de-meaux' }.variants.label",
                        equalTo(List.of("200 g", "Half wheel")));
    }

    @Test
    void emptyCatalog_givesSomeProductsImagesWithTheirEdgeCases() {
        seeder.run();

        var catalog = spec().build()
                .when().get("/public/catalog")
                .then()
                .statusCode(200)
                // only alt text that was set; the rest fall back to the product name
                .body("categories[0].products.find { it.slug == 'brie-de-meaux' }.images[0].alt",
                        equalTo("A wedge of Brie de Meaux showing its bloomy white rind"))
                .body("categories[0].products.find { it.slug == 'comte-24-month' }.images[0].alt",
                        equalTo("Comté 24 Month"))
                // a transparent PNG stays PNG; an opaque one becomes JPEG
                .body("categories.find { it.slug == 'olives-antipasti' }.products"
                        + ".find { it.slug == 'kalamata-olives' }.images[0].url", endsWith(".png"))
                .body("categories.find { it.slug == 'bread-bakery' }.products"
                        + ".find { it.slug == 'sourdough-loaf' }.images[0].url", endsWith(".jpg"))
                // and some products have none
                .body("categories[0].products.find { it.slug == 'aged-cheddar' }.images", empty())
                // 9 seeded, minus Truffle Salt (inactive) and Panettone (inactive category)
                .body("categories.products.flatten().findAll { !it.images.isEmpty() }", hasSize(7))
                .extract();

        String prosciutto = catalog.path("categories.find { it.slug == 'charcuterie' }.products"
                + ".find { it.slug == 'prosciutto-di-parma' }.images[0].url");
        BufferedImage scaled = TestImages.decode(TestImages.get(prosciutto).body());
        assertThat(scaled.getWidth()).isEqualTo(2400); // seeded at 3200 x 2400
    }

    @Test
    void secondRun_addsNothing() {
        seeder.run();
        seeder.run();

        assertThat(categoryRepo.count()).isEqualTo(7);
        assertThat(productRepo.count()).isEqualTo(18);
    }

    @Test
    void catalogWithAnyData_isLeftAlone() {
        getTestFixture().getCategoryFactory().create();

        seeder.run();

        assertThat(categoryRepo.count()).isEqualTo(1);
        assertThat(productRepo.count()).isZero();
    }
}
