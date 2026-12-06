package com.deli.backend.product;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.nullValue;

import java.awt.image.BufferedImage;
import java.net.http.HttpResponse;
import java.util.Arrays;
import java.util.HashMap;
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
import com.deli.backend.common.factory.product.ProductImageFactory;
import com.deli.backend.common.factory.product.ProductImageFactoryOptions;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductImage;
import com.deli.backend.user.entities.User;

import io.restassured.path.json.JsonPath;

class PutProductImageIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/products/{id}/image";
    private static final String UPLOADS = "/products/{id}/image/uploads";

    private final ProductImageRepository imageRepository;

    @Autowired
    public PutProductImageIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            ProductImageRepository imageRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.imageRepository = imageRepository;
    }

    private User createUser(Role role) {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(role).build());
    }

    private ProductImageFactory images() {
        return getTestFixture().getProductImageFactory();
    }

    /** What the CRM does first: ask for an upload URL, then PUT the file to it. Returns the upload id. */
    private UUID upload(User user, UUID productId, String contentType, byte[] file) {
        JsonPath ticket = spec().withJwt(user).withCsrf()
                .build()
                .body(Map.of("contentType", contentType, "sizeBytes", file.length))
                .when().post(UPLOADS, productId)
                .then().statusCode(200)
                .extract().jsonPath();
        int status = TestImages.put(ticket.getString("uploadUrl"),
                ticket.getMap("headers", String.class, String.class), file);
        assertThat(status).isEqualTo(201);
        return UUID.fromString(ticket.getString("uploadId"));
    }

    private static Map<String, Object> body(UUID uploadId, String altText) {
        Map<String, Object> body = new HashMap<>();
        body.put("uploadId", uploadId);
        body.put("altText", altText);
        return body;
    }

    @Nested
    class WithAdminJwt {

        @Test
        void phonePhoto_returns200AndPublishesItUprightWithoutMetadata() {
            User admin = createUser(Role.ADMIN);
            Product product = getTestFixture().getProductFactory().create();
            // 40×20, tagged "rotate 90° clockwise", with metadata that mustn't be published
            byte[] photo = TestImages.jpegWithExif(40, 20, 6, "GPS 34.9285S 138.6007E");
            UUID uploadId = upload(admin, product.getId(), "image/jpeg", photo);

            String url = spec().withJwt(admin).withCsrf()
                    .build()
                    .body(body(uploadId, "  A wedge of   brie "))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"))
                    .body("id", equalTo(product.getId().toString()))
                    .body("image.altText", equalTo("A wedge of brie"))
                    .extract().path("image.url");

            // anonymous read from the public container
            HttpResponse<byte[]> image = TestImages.get(url);
            assertThat(image.statusCode()).isEqualTo(200);
            assertThat(image.headers().firstValue("Content-Type")).contains("image/jpeg");
            assertThat(image.headers().firstValue("Cache-Control")).hasValueSatisfying(
                    value -> assertThat(value).contains("immutable"));
            assertThat(url).endsWith(".jpg");
            BufferedImage published = TestImages.decode(image.body());
            assertThat(published.getWidth()).isEqualTo(20); // rotated upright
            assertThat(published.getHeight()).isEqualTo(40);
            assertThat(TestImages.contains(image.body(), "Exif")).isFalse();
            assertThat(TestImages.contains(image.body(), "GPS")).isFalse();
            assertThat(images().uploadExists(product.getId(), uploadId)).isFalse(); // cleaned up
            assertThat(imageRepository.count()).isEqualTo(1);
        }

        @Test
        void largePhoto_isScaledDownToTheMaxEdge() {
            User admin = createUser(Role.ADMIN);
            Product product = getTestFixture().getProductFactory().create();
            UUID uploadId = upload(admin, product.getId(), "image/jpeg", TestImages.jpeg(3000, 1500));

            String url = spec().withJwt(admin).withCsrf()
                    .build()
                    .body(body(uploadId, null))
                    .when().put(ENDPOINT, product.getId())
                    .then().statusCode(200)
                    .extract().path("image.url");

            BufferedImage published = TestImages.decode(TestImages.get(url).body());
            assertThat(published.getWidth()).isEqualTo(2400);
            assertThat(published.getHeight()).isEqualTo(1200);
        }

        @Test
        void transparentPng_staysPng() {
            User admin = createUser(Role.ADMIN);
            Product product = getTestFixture().getProductFactory().create();
            UUID uploadId = upload(admin, product.getId(), "image/png", TestImages.png(40, 40, true));

            String url = spec().withJwt(admin).withCsrf()
                    .build()
                    .body(body(uploadId, null))
                    .when().put(ENDPOINT, product.getId())
                    .then().statusCode(200)
                    .extract().path("image.url");

            assertThat(url).endsWith(".png");
            assertThat(TestImages.get(url).headers().firstValue("Content-Type")).contains("image/png");
        }

        @Test
        void tooManyPixels_returns400WithoutDecoding() {
            User admin = createUser(Role.ADMIN);
            Product product = getTestFixture().getProductFactory().create();
            UUID uploadId = upload(admin, product.getId(), "image/png", TestImages.pngHeaderClaiming(10_000, 10_000));

            spec().withJwt(admin).withCsrf()
                    .build()
                    .body(body(uploadId, null))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.uploadId[0]", equalTo("the image is 100.0 megapixels; the most allowed is 25.0"));

            assertThat(images().uploadExists(product.getId(), uploadId)).isFalse();
            assertThat(images().repoEmpty()).isTrue();
        }

        @Test
        void corruptImage_returns400() {
            User admin = createUser(Role.ADMIN);
            Product product = getTestFixture().getProductFactory().create();
            byte[] corrupt = Arrays.copyOf(TestImages.JPEG, 40); // right signature, truncated
            UUID uploadId = upload(admin, product.getId(), "image/jpeg", corrupt);

            spec().withJwt(admin).withCsrf()
                    .build()
                    .body(body(uploadId, null))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(400)
                    .body("errors.uploadId[0]", equalTo("the uploaded file could not be read as an image"));
        }

        @Test
        void typeComesFromTheBytesNotTheClaimedContentType() {
            User admin = createUser(Role.ADMIN);
            Product product = getTestFixture().getProductFactory().create();
            // the browser said WebP, but the bytes are a JPEG
            UUID uploadId = upload(admin, product.getId(), "image/webp", TestImages.JPEG);

            String url = spec().withJwt(admin).withCsrf()
                    .build()
                    .body(body(uploadId, null))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(200)
                    .body("image.altText", nullValue())
                    .extract().path("image.url");

            assertThat(url).endsWith(".jpg");
            assertThat(TestImages.get(url).headers().firstValue("Content-Type")).contains("image/jpeg");
        }

        @Test
        void replacingAnImage_updatesTheRowAndDeletesTheOldBlob() {
            User admin = createUser(Role.ADMIN);
            ProductImage old = images().create(ProductImageFactoryOptions.builder().altText("Old photo").build());
            UUID productId = old.getProduct().getId();
            UUID uploadId = upload(admin, productId, "image/png", TestImages.PNG);

            spec().withJwt(admin).withCsrf()
                    .build()
                    .body(body(uploadId, null))
                    .when().put(ENDPOINT, productId)
                    .then()
                    .statusCode(200)
                    .body("image.altText", nullValue()); // full replacement: the old alt text goes too

            assertThat(images().publishedExists(old.getStorageKey())).isFalse();
            assertThat(imageRepository.count()).isEqualTo(1);
            assertThat(imageRepository.findAll().get(0).getId()).isEqualTo(old.getId()); // updated in place
        }

        @Test
        void unknownUpload_returns400OnUploadId() {
            Product product = getTestFixture().getProductFactory().create();

            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(UUID.randomUUID(), null))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.uploadId[0]", equalTo("upload not found or expired; upload the file again"));

            assertThat(images().repoEmpty()).isTrue();
        }

        @Test
        void uploadMadeForAnotherProduct_returns400() {
            User admin = createUser(Role.ADMIN);
            Product other = getTestFixture().getProductFactory().create();
            Product product = getTestFixture().getProductFactory().create();
            UUID uploadId = upload(admin, other.getId(), "image/png", TestImages.PNG);

            spec().withJwt(admin).withCsrf()
                    .build()
                    .body(body(uploadId, null))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(400)
                    .body("errors", hasKey("uploadId"));

            assertThat(images().repoEmpty()).isTrue();
        }

        @Test
        void notAnImage_returns400AndDeletesTheUpload() {
            User admin = createUser(Role.ADMIN);
            Product product = getTestFixture().getProductFactory().create();
            UUID uploadId = upload(admin, product.getId(), "image/png", "<svg onload=alert(1)>".getBytes());

            spec().withJwt(admin).withCsrf()
                    .build()
                    .body(body(uploadId, null))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors.uploadId[0]", equalTo("the uploaded file is not a JPEG, PNG or WebP image"));

            assertThat(images().uploadExists(product.getId(), uploadId)).isFalse();
            assertThat(images().repoEmpty()).isTrue();
        }

        @Test
        void largerThanTheLimit_returns400() {
            Product product = getTestFixture().getProductFactory().create();
            UUID uploadId = UUID.randomUUID();
            // the size check on the upload request is only a hint: the browser can send more
            images().putUpload(product.getId(), uploadId, TestImages.pngOfSize(1048577));

            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(uploadId, null))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(400)
                    .body("errors.uploadId[0]", equalTo("the uploaded file is larger than 1 MB"));

            assertThat(images().uploadExists(product.getId(), uploadId)).isFalse();
        }

        @Test
        void emptyFile_returns400() {
            Product product = getTestFixture().getProductFactory().create();
            UUID uploadId = UUID.randomUUID();
            images().putUpload(product.getId(), uploadId, new byte[0]);

            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(uploadId, null))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(400)
                    .body("errors.uploadId[0]", equalTo("the uploaded file is empty"));
        }

        @Test
        void invalidBody_returns400OnEachField() {
            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(Map.of("altText", "x".repeat(256)))
                    .when().put(ENDPOINT, getTestFixture().getProductFactory().create().getId())
                    .then()
                    .statusCode(400)
                    .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                    .body("errors", hasKey("uploadId"))
                    .body("errors", hasKey("altText"));
        }

        @Test
        void unknownProduct_returns404() {
            spec().withJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(UUID.randomUUID(), null))
                    .when().put(ENDPOINT, UUID.randomUUID())
                    .then()
                    .statusCode(404)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/not-found"));
        }

        @Test
        void withoutCsrf_returns403() {
            spec().withJwt(createUser(Role.ADMIN))
                    .build()
                    .body(body(UUID.randomUUID(), null))
                    .when().put(ENDPOINT, getTestFixture().getProductFactory().create().getId())
                    .then()
                    .statusCode(403)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                    .body("type", endsWith("/problems/csrf-token-invalid"));
        }
    }

    @Nested
    class WithEditorJwt {

        @Test
        void uploadedImage_returns200AndSavesIt() {
            User editor = createUser(Role.EDITOR);
            Product product = getTestFixture().getProductFactory().create();
            UUID uploadId = upload(editor, product.getId(), "image/webp", TestImages.WEBP);

            spec().withJwt(editor).withCsrf()
                    .build()
                    .body(body(uploadId, "Olives in a bowl"))
                    .when().put(ENDPOINT, product.getId())
                    .then()
                    .statusCode(200)
                    .body(matchesJsonSchemaInClasspath("schemas/product.json"));

            ProductImage saved = imageRepository.findAll().get(0);
            assertThat(saved.getStorageKey()).matches(".+\\.(jpg|png)$"); // WebP is stored as JPEG or PNG
            assertThat(saved.getAltText()).isEqualTo("Olives in a bowl");
        }
    }

    @Nested
    class WithExpiredJwt {

        @Test
        void returns401() {
            spec().withExpiredJwt(createUser(Role.ADMIN)).withCsrf()
                    .build()
                    .body(body(UUID.randomUUID(), null))
                    .when().put(ENDPOINT, getTestFixture().getProductFactory().create().getId())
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
                    .body(body(UUID.randomUUID(), null))
                    .when().put(ENDPOINT, getTestFixture().getProductFactory().create().getId())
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
                    .body(body(UUID.randomUUID(), null))
                    .when().put(ENDPOINT, getTestFixture().getProductFactory().create().getId())
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
