package com.deli.backend.storage;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.models.BlobCorsRule;
import com.azure.storage.blob.models.BlobServiceProperties;
import com.deli.backend.auth.JwtService;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;

/**
 * Against the real Azurite, which dev and the ITs share: setting up as the test profile must keep
 * dev's CORS origin, so a {@code make test} run doesn't break the dev CRM's uploads.
 */
class LocalStorageSetupIT extends IntegrationTestSuite {

    private static final String DEV_ORIGIN = "http://localhost:5173";
    private static final String TEST_ORIGIN = "https://crm.deli.test";

    private final LocalStorageSetup setup;
    private final BlobServiceClient service;
    private final StorageProperties storage;

    @Autowired
    LocalStorageSetupIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository,
            LocalStorageSetup setup, BlobServiceClient service, StorageProperties storage) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.setup = setup;
        this.service = service;
        this.storage = storage;
    }

    /** The status of a browser's CORS preflight for an upload PUT from {@code origin}. */
    private int preflightStatus(String origin) {
        return given()
                .header("Origin", origin)
                .header("Access-Control-Request-Method", "PUT")
                .header("Access-Control-Request-Headers", "x-ms-blob-type,content-type")
                .when().options(storage.endpoint() + "/" + storage.uploadContainer() + "/any-blob")
                .then().extract().statusCode();
    }

    @Test
    void run_keepsAnotherProfilesOriginAndAddsItsOwn() {
        // as if the dev API had set up last (dev's origin only)
        service.setProperties(new BlobServiceProperties().setCors(List.of(new BlobCorsRule()
                .setAllowedOrigins(DEV_ORIGIN).setAllowedMethods(LocalStorageSetup.UPLOAD_METHODS)
                .setAllowedHeaders("*").setExposedHeaders("*").setMaxAgeInSeconds(3600))));

        setup.run(null);

        List<String> origins = service.getProperties().getCors().stream()
                .filter(rule -> LocalStorageSetup.UPLOAD_METHODS.equals(rule.getAllowedMethods()))
                .flatMap(rule -> List.of(rule.getAllowedOrigins().split(",")).stream())
                .toList();
        assertThat(origins).contains(DEV_ORIGIN, TEST_ORIGIN);
        // and Azurite really answers both browsers' preflights
        assertThat(preflightStatus(DEV_ORIGIN)).isEqualTo(200);
        assertThat(preflightStatus(TEST_ORIGIN)).isEqualTo(200);
        assertThat(preflightStatus("https://evil.test")).isEqualTo(403);
    }

    @Test
    void run_twice_changesNothingTheSecondTime() {
        setup.run(null);
        List<BlobCorsRule> before = service.getProperties().getCors();

        setup.run(null);

        List<BlobCorsRule> after = service.getProperties().getCors();
        assertThat(after).hasSameSizeAs(before);
        assertThat(after.stream().map(BlobCorsRule::getAllowedOrigins))
                .containsExactlyElementsOf(before.stream().map(BlobCorsRule::getAllowedOrigins).toList());
    }
}
