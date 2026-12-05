package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.product.CategoryFactoryOptions;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.common.utils.SlugResolver;
import com.deli.backend.product.entities.Category;
import com.deli.backend.user.entities.User;

/**
 * Simulates the check-then-act race on category slugs: another request claims a slug between
 * {@link SlugResolver}'s "is it free?" check and our INSERT/UPDATE. The resolver is mocked to
 * hand back a slug that is already taken, as if its check had passed, so the write reaches SQL
 * Server and trips {@code uq_categories_slug}. That must come back as a 409, not a 500.
 *
 * <p>Kept out of the per-endpoint ITs because {@code @MockitoBean} replaces the real resolver for
 * the whole class (and gives it its own Spring context).
 */
class CategorySlugRaceIT extends IntegrationTestSuite {

    @MockitoBean
    private SlugResolver slugResolver;

    private final CategoryRepository categoryRepository;

    @Autowired
    public CategorySlugRaceIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository, CategoryRepository categoryRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.categoryRepository = categoryRepository;
    }

    private User createAdmin() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.ADMIN).build());
    }

    @Test
    void post_slugTakenAfterCheck_returns409AndCreatesNothing() {
        getTestFixture().getCategoryFactory().create(CategoryFactoryOptions.builder().slug("dairy").build());
        when(slugResolver.resolve(any(), any(), any())).thenReturn("dairy");

        spec().withJwt(createAdmin()).withCsrf()
                .build()
                .body(Map.of("name", "Dairy"))
                .when().post("/categories")
                .then()
                .statusCode(409)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/conflict"));

        assertThat(categoryRepository.count()).isEqualTo(1);
    }

    @Test
    void patch_slugTakenAfterCheck_returns409AndDoesNotUpdate() {
        getTestFixture().getCategoryFactory().create(CategoryFactoryOptions.builder().slug("cheese").build());
        Category dairy = getTestFixture().getCategoryFactory()
                .create(CategoryFactoryOptions.builder().name("Dairy").slug("dairy").build());
        when(slugResolver.resolve(any(), any(), any())).thenReturn("cheese");

        spec().withJwt(createAdmin()).withCsrf()
                .build()
                .body(Map.of("name", "Dairy & Eggs", "slug", "cheese"))
                .when().patch("/categories/{id}", dairy.getId())
                .then()
                .statusCode(409)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/conflict"));

        // the whole update rolled back, including the name change
        Category reloaded = categoryRepository.findById(dairy.getId()).orElseThrow();
        assertThat(reloaded.getSlug()).isEqualTo("dairy");
        assertThat(reloaded.getName()).isEqualTo("Dairy");
    }
}
