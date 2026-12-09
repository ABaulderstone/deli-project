package com.deli.backend.shop;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.shop.SiteBannerFactoryOptions;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.Product;
import com.deli.backend.shop.entities.BannerLinkType;
import com.deli.backend.user.entities.User;

class GetShopBannerIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/shop/banner";

    @Autowired
    public GetShopBannerIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User user(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    @Nested
    class WithEditorJwt {

        @Test
        void neverSaved_returnsAnEmptyBannerThatsOff() {
            spec().withJwt(user(Role.EDITOR))
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/banner.json"))
                    .body("enabled", equalTo(false))
                    .body("text", nullValue())
                    .body("link", nullValue());
        }

        @Test
        void productLink_includesTheProductsIdAndName() {
            Product brie = getTestFixture().getProductFactory().create();
            getTestFixture().getSiteBannerFactory().create(SiteBannerFactoryOptions.builder()
                    .text("Brie of the week").link(BannerLinkType.PRODUCT, brie.getId()).build());

            spec().withJwt(user(Role.EDITOR))
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/banner.json"))
                    .body("enabled", equalTo(true))
                    .body("text", equalTo("Brie of the week"))
                    .body("link.type", equalTo("PRODUCT"))
                    .body("link.id", equalTo(brie.getId().toString()))
                    .body("link.name", equalTo(brie.getName()));
        }

        @Test
        void linkedProductDeleted_readsAsNoLink() {
            Product brie = getTestFixture().getProductFactory().create();
            getTestFixture().getSiteBannerFactory().create(SiteBannerFactoryOptions.builder()
                    .link(BannerLinkType.PRODUCT, brie.getId()).build());
            User admin = user(Role.ADMIN);
            spec().withJwt(admin).withCsrf().build().when().delete("/products/{id}", brie.getId())
                    .then().statusCode(204);

            spec().withJwt(user(Role.EDITOR))
                    .build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/banner.json"))
                    .body("link", nullValue());
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().build()
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(user(Role.EDITOR))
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
}
