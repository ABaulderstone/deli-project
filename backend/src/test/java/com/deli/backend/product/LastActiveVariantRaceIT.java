package com.deli.backend.product;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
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
import com.deli.backend.user.entities.User;

import io.restassured.specification.RequestSpecification;

/**
 * Two staff members each remove one of a product's last two active variants at the same moment.
 * Each request alone is allowed; together they'd leave no active variant. The product row lock in
 * {@code ProductVariantService} makes the second request wait and then see the first's result, so
 * exactly one succeeds and the other gets 409. Without the lock both could read "two active" and
 * both commit. Repeated because a single run may not overlap.
 */
class LastActiveVariantRaceIT extends IntegrationTestSuite {

    private static final String VARIANT = "/products/{productId}/variants/{variantId}";

    private ExecutorService pool;
    private User admin;

    @Autowired
    public LastActiveVariantRaceIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @BeforeEach
    void setUp() {
        pool = Executors.newFixedThreadPool(2);
        admin = getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build());
    }

    @AfterEach
    void tearDown() {
        pool.shutdownNow();
    }

    private Product createProductWithTwoActiveVariants() {
        return getTestFixture().getProductFactory().create(ProductFactoryOptions.builder()
                .variants(List.of(ProductVariantFactoryOptions.builder().label("Small").build(),
                        ProductVariantFactoryOptions.builder().label("Large").build()))
                .build());
    }

    private List<ProductVariant> variantsOf(Product product) {
        return getTestFixture().getProductFactory().findVariants(product.getId());
    }

    /** Runs both requests together (released by one latch) and returns their status codes. */
    private List<Integer> runTogether(Callable<Integer> first, Callable<Integer> second) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        Future<Integer> a = pool.submit(() -> {
            start.await();
            return first.call();
        });
        Future<Integer> b = pool.submit(() -> {
            start.await();
            return second.call();
        });
        start.countDown();
        return List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
    }

    private RequestSpecification request() {
        return spec().withJwt(admin).withCsrf().build();
    }

    @RepeatedTest(5)
    void twoDeletes_exactlyOneSucceeds() throws Exception {
        Product product = createProductWithTwoActiveVariants();
        List<ProductVariant> variants = variantsOf(product);
        RequestSpecification deleteSmall = request();
        RequestSpecification deleteLarge = request();

        List<Integer> statuses = runTogether(
                () -> deleteSmall.when().delete(VARIANT, product.getId(), variants.get(0).getId()).statusCode(),
                () -> deleteLarge.when().delete(VARIANT, product.getId(), variants.get(1).getId()).statusCode());

        assertThat(statuses).containsExactlyInAnyOrder(204, 409);
        assertThat(variantsOf(product)).hasSize(1).allMatch(ProductVariant::isActive);
    }

    @RepeatedTest(5)
    void deleteAndDeactivate_exactlyOneSucceeds() throws Exception {
        Product product = createProductWithTwoActiveVariants();
        List<ProductVariant> variants = variantsOf(product);
        RequestSpecification deleteSmall = request();
        RequestSpecification deactivateLarge = request()
                .body(Map.of("label", "Large", "active", false));

        List<Integer> statuses = runTogether(
                () -> deleteSmall.when().delete(VARIANT, product.getId(), variants.get(0).getId()).statusCode(),
                () -> deactivateLarge.when().put(VARIANT, product.getId(), variants.get(1).getId()).statusCode());

        // whichever wins (204 for the delete, 200 for the deactivation), the other must be refused
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(1);
        assertThat(statuses).anyMatch(status -> status == 200 || status == 204);
        assertThat(variantsOf(product)).filteredOn(ProductVariant::isActive).hasSize(1);
    }
}
