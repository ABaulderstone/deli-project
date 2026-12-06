package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.product.ProductFactoryOptions;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.common.utils.SlugResolver;
import com.deli.backend.product.entities.Product;

/**
 * Simulates another request taking a product slug between {@link SlugResolver}'s check and our
 * INSERT: the resolver is mocked to return a slug that's already taken, so the write trips
 * {@code uq_products_slug}. That must be a 409 with nothing saved (no orphan variants), not a 500.
 * Its own class because {@code @MockitoBean} replaces the resolver for the whole context.
 */
class ProductSlugRaceIT extends IntegrationTestSuite {

    @MockitoBean
    private SlugResolver slugResolver;

    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;

    @Autowired
    public ProductSlugRaceIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            ProductRepository productRepository, ProductVariantRepository variantRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
    }

    @Test
    void post_slugTakenAfterCheck_returns409AndSavesNothing() {
        Product existing = getTestFixture().getProductFactory()
                .create(ProductFactoryOptions.builder().slug("brie").build());
        when(slugResolver.resolve(any(), any(), any())).thenReturn("brie");

        spec().withJwt(getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build()))
                .withCsrf()
                .build()
                .body(Map.of("categoryId", existing.getCategory().getId(), "name", "Brie",
                        "variants", List.of(Map.of("label", "Standard", "price", "5.00", "wholesalePrice", "3.00"))))
                .when().post("/products")
                .then()
                .statusCode(409)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/conflict"));

        assertThat(productRepository.count()).isEqualTo(1);
        assertThat(variantRepository.count()).isEqualTo(1);
    }
}
