package com.deli.backend.config.seeder;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.transaction.support.TransactionTemplate;

import com.deli.backend.auth.JwtService;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.product.CategoryRepository;
import com.deli.backend.product.CategoryService;
import com.deli.backend.product.ProductRepository;
import com.deli.backend.product.ProductService;
import com.deli.backend.product.ProductVariantService;

/**
 * The dev seeders are {@code @Profile("dev")}, so they're built by hand here from the real
 * services. Seeding through the services means every sample item passes the API's validation;
 * this test fails if one doesn't. It also checks the edge cases land as intended, using
 * {@code /public/catalog} on realistic data.
 */
class DevCatalogSeederIT extends IntegrationTestSuite {

    private final CategoryRepository categoryRepo;
    private final ProductRepository productRepo;
    private final DevCatalogSeeder seeder;

    @Autowired
    public DevCatalogSeederIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            CategoryRepository categoryRepo, ProductRepository productRepo, CategoryService categoryService,
            ProductService productService, ProductVariantService variantService,
            TransactionTemplate transactionTemplate) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.categoryRepo = categoryRepo;
        this.productRepo = productRepo;
        this.seeder = new DevCatalogSeeder(categoryRepo, productRepo, new CategorySeeder(categoryService),
                new ProductSeeder(productService, variantService), transactionTemplate);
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
