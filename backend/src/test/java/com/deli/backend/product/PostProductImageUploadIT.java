package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;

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
import com.deli.backend.common.TestImages;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.Product;
import com.deli.backend.user.entities.User;

import io.restassured.path.json.JsonPath;

class PostProductImageUploadIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/products/{id}/image/uploads";

    @Autowired
    public PostProductImageUploadIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User createUser(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    private Product createProduct() {
        return getTestFixture().getProductFactory().create();
    }

    private static Map<String, Object> body(String contentType, long sizeBytes) {
        return Map.of("contentType", contentType, "sizeBytes", sizeBytes);
    }

    @Nested
    class WithAdminJwt {

        @Test
        void validRequest_returns200WithAUrlTheBrowserCanPutTheFileTo() {
            Product product = createProduct();

            JsonPath response = spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body("image/png", TestImages.PNG.length))
                    .when().post(ENDPOINT, product.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/image-upload.json"))
                    .body("headers.'Content-Type'", equalTo("image/png"))
                    .body("maxBytes", equalTo(1048576))
                    .extract().jsonPath();

            UUID uploadId = UUID.fromString(response.getString("uploadId"));
            Map<String, String> headers = response.getMap("headers", String.class, String.class);
            int status = TestImages.put(response.getString("uploadUrl"), headers, TestImages.PNG);

            assertThat(status).isEqualTo(201);
            assertThat(getTestFixture().getProductImageFactory().uploadExists(product.getId(), uploadId)).isTrue();
        }

        @Test
        void uploadUrl_isCreateOnly() {
            Product product = createProduct();
            JsonPath response = spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body("image/png", TestImages.PNG.length))
                    .when().post(ENDPOINT, product.getId())
                    .then().statusCode(200)
                    .extract().jsonPath();
            String url = response.getString("uploadUrl");
            Map<String, String> headers = response.getMap("headers", String.class, String.class);

            assertThat(TestImages.put(url, headers, TestImages.PNG)).isEqualTo(201);
            // can't overwrite the file, or read it back
            assertThat(TestImages.put(url, headers, TestImages.JPEG)).isGreaterThanOrEqualTo(400);
            assertThat(TestImages.get(url).statusCode()).isEqualTo(403);
        }

        @Test
        void unsupportedContentType_returns400OnContentType() {
            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body("image/gif", 100))
                    .when().post(ENDPOINT, createProduct().getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("type", endsWith("/problems/validation-error"))
                    .body("errors", hasKey("contentType"));
        }

        @Test
        void tooLarge_returns400OnSizeBytes() {
            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body("image/jpeg", 1048577))
                    .when().post(ENDPOINT, createProduct().getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.sizeBytes[0]", equalTo("must be at most 1 MB"));
        }

        @Test
        void missingFields_returns400OnEach() {
            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(Map.of())
                    .when().post(ENDPOINT, createProduct().getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("contentType"))
                    .body("errors", hasKey("sizeBytes"));
        }

        @Test
        void unknownProduct_returns404() {
            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body("image/png", 100))
                    .when().post(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/not-found"));
        }

        @Test
        void withoutCsrf_returns403() {
            spec().withJwt(createUser(Role.ADMIN))
                    .build()
                    .body(body("image/png", 100))
                    .when().post(ENDPOINT, createProduct().getId())
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void validRequest_returns200() {
            spec().withJwt(createUser(Role.EDITOR)).withCsrf()
                    .build()
                    .body(body("image/webp", 100))
                    .when().post(ENDPOINT, createProduct().getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/image-upload.json"))
                    .body("headers.'Content-Type'", equalTo("image/webp"));
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body("image/png", 100))
                    .when().post(ENDPOINT, createProduct().getId())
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
                    .body(body("image/png", 100))
                    .when().post(ENDPOINT, createProduct().getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().withCsrf()
                    .build()
                    .body(body("image/png", 100))
                    .when().post(ENDPOINT, createProduct().getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
