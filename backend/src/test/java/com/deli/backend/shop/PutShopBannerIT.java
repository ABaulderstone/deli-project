package com.deli.backend.shop;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;
import com.deli.backend.shop.entities.BannerLinkType;
import com.deli.backend.shop.entities.SiteBanner;
import com.deli.backend.user.entities.User;

class PutShopBannerIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/shop/banner";

    @Autowired
    public PutShopBannerIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User user(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    /** A banner body; {@code null} values are sent as JSON nulls. */
    private static Map<String, Object> banner(Boolean enabled, String text, Map<String, Object> link,
            String startsAt, String endsAt) {
        Map<String, Object> body = new HashMap<>();
        body.put("enabled", enabled);
        body.put("text", text);
        body.put("link", link);
        body.put("startsAt", startsAt);
        body.put("endsAt", endsAt);
        return body;
    }

    private static Map<String, Object> link(String type, UUID id) {
        Map<String, Object> link = new HashMap<>();
        link.put("type", type);
        link.put("id", id);
        return link;
    }

    private boolean nothingSaved() {
        return getTestFixture().getSiteBannerFactory().repoEmpty();
    }

    @Nested
    class WithAdminJwt {

        @Test
        void firstSave_returns200AndStoresTheBanner() {
            Product brie = getTestFixture().getProductFactory().create();

            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(banner(true, "  Brie of the week  ", link("PRODUCT", brie.getId()),
                            "2026-12-20T00:00:00Z", "2026-12-27T13:00:00Z"))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/banner.json"))
                    .body("enabled", equalTo(true))
                    .body("text", equalTo("Brie of the week"))
                    .body("link.type", equalTo("PRODUCT"))
                    .body("link.name", equalTo(brie.getName()))
                    .body("startsAt", equalTo("2026-12-20T00:00:00Z"))
                    .body("endsAt", equalTo("2026-12-27T13:00:00Z"));

            SiteBanner saved = getTestFixture().getSiteBannerFactory().find();
            assertThat(saved.getText()).isEqualTo("Brie of the week");
            assertThat(saved.getLinkProductId()).isEqualTo(brie.getId());
            assertThat(saved.getEndsAt()).isEqualTo(Instant.parse("2026-12-27T13:00:00Z"));
        }

        @Test
        void replacesTheSavedBanner_clearingWhatIsLeftOut() {
            Category cheese = getTestFixture().getCategoryFactory().create();
            getTestFixture().getSiteBannerFactory().create();

            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(banner(false, "Back soon", link("CATEGORY", cheese.getId()), null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("enabled", equalTo(false))
                    .body("link.type", equalTo("CATEGORY"))
                    .body("link.name", equalTo(cheese.getName()))
                    .body("startsAt", nullValue());

            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(banner(true, "Extended Christmas hours", link("HOURS", null), null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("link.type", equalTo("HOURS"))
                    .body("link.id", nullValue());

            SiteBanner saved = getTestFixture().getSiteBannerFactory().find();
            assertThat(saved.getLinkType()).isEqualTo(BannerLinkType.HOURS);
            assertThat(saved.getLinkCategoryId()).isNull();
        }

        @Test
        void offWithNoText_isAllowed() {
            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(banner(false, "  ", null, null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body("text", nullValue());
        }

        @Test
        void onWithoutText_returns400OnText() {
            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(banner(true, " ", null, null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.text", equalTo(List.of("is required while the banner is on")));

            assertThat(nothingSaved()).isTrue();
        }

        @Test
        void textOver120Characters_returns400OnText() {
            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(banner(true, "x".repeat(121), null, null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body("errors.text", notNullValue());
        }

        @Test
        void endBeforeStart_returns400OnEndsAt() {
            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(banner(true, "Sale", null, "2026-12-20T00:00:00Z", "2026-12-19T00:00:00Z"))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.endsAt", equalTo(List.of("must be after the start")));

            assertThat(nothingSaved()).isTrue();
        }

        @Test
        void productLinkWithoutId_returns400OnLinkId() {
            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(banner(true, "Sale", link("PRODUCT", null), null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body("errors.'link.id'", equalTo(List.of("choose a product")));
        }

        @Test
        void unknownProduct_returns400OnLinkId() {
            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(banner(true, "Sale", link("PRODUCT", UUID.randomUUID()), null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.'link.id'", equalTo(List.of("doesn't match a product")));

            assertThat(nothingSaved()).isTrue();
        }

        @Test
        void unknownCategory_returns400OnLinkId() {
            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(banner(true, "Sale", link("CATEGORY", UUID.randomUUID()), null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body("errors.'link.id'", equalTo(List.of("doesn't match a category")));
        }

        @Test
        void unknownLinkType_returns400OnLinkType() {
            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(banner(true, "Sale", link("WEBSITE", null), null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body("errors.'link.type'", notNullValue());
        }

        @Test
        void missingEnabled_returns400() {
            spec().withJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(banner(null, "Sale", null, null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(400)
                    .body("errors.enabled", notNullValue());
        }

        @Test
        void withoutCsrf_returns403AndSavesNothing() {
            spec().withJwt(user(Role.ADMIN))
                    .build()
                    .body(banner(true, "Sale", null, null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));

            assertThat(nothingSaved()).isTrue();
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void validBanner_returns200AndSaves() {
            spec().withJwt(user(Role.EDITOR)).withCsrf()
                    .build()
                    .body(banner(true, "Open late Thursdays", null, null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/banner.json"));

            assertThat(getTestFixture().getSiteBannerFactory().find().getText()).isEqualTo("Open late Thursdays");
        }
    }

    @Nested
    class WithNonStaffJwt {

        @Test
        void returns403() {
            spec().withJwtForRole("CUSTOMER").withCsrf()
                    .build()
                    .body(banner(true, "Sale", null, null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/access-denied"));

            assertThat(nothingSaved()).isTrue();
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(user(Role.ADMIN)).withCsrf()
                    .build()
                    .body(banner(true, "Sale", null, null, null))
                    .when().put(ENDPOINT)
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
                    .body(banner(true, "Sale", null, null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401AndSavesNothing() {
            spec().withCsrf()
                    .build()
                    .body(banner(true, "Sale", null, null, null))
                    .when().put(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));

            assertThat(nothingSaved()).isTrue();
        }
    }
}
