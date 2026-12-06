package com.deli.backend.auth.mfa;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.startsWith;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

import io.restassured.path.json.JsonPath;

class PostMfaSetupIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/auth/mfa/setup";
    private static final String PASSWORD = "Password1!";

    @Autowired
    public PostMfaSetupIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User maintainer() {
        return getTestFixture().getUserFactory().create(
                UserFactoryOptions.builder().rawPassword(PASSWORD).role(Role.MAINTAINER).build());
    }

    private String pendingFor(User user) {
        return spec().build()
                .body(Map.of("email", user.getEmail(), "password", PASSWORD))
                .when().post("/auth/login")
                .then().statusCode(200)
                .extract().cookie("mfa_pending");
    }

    @Test
    void notYetEnrolled_returnsASecretAndOtpauthUri_storedEncryptedAndPending() {
        User user = maintainer();

        JsonPath setup = spec().withCsrf().build()
                .cookie("mfa_pending", pendingFor(user))
                .when().post(ENDPOINT)
                .then()
                .statusCode(200)
                .body(matchesJsonSchemaInClasspath("schemas/mfa-setup.json"))
                .body("otpauthUri", startsWith("otpauth://totp/Deli%20CRM%3A"))
                .extract().jsonPath();

        assertThat(setup.getString("otpauthUri")).contains("secret=" + setup.getString("secret"));
        var stored = getTestFixture().getUserMfaFactory().find(user.getId());
        assertThat(stored.isEnabled()).isFalse(); // not until a code confirms it
        assertThat(new String(stored.getSecretEncrypted())).doesNotContain(setup.getString("secret"));
    }

    @Test
    void calledAgain_replacesTheSecret() {
        User user = maintainer();
        String pending = pendingFor(user);

        String first = spec().withCsrf().build().cookie("mfa_pending", pending)
                .when().post(ENDPOINT).then().statusCode(200).extract().path("secret");
        String second = spec().withCsrf().build().cookie("mfa_pending", pending)
                .when().post(ENDPOINT).then().statusCode(200).extract().path("secret");

        assertThat(second).isNotEqualTo(first);
    }

    @Test
    void alreadyEnrolled_aVerifyTicketCantStartSetup() {
        User user = maintainer();
        getTestFixture().getUserMfaFactory().enrol(user.getId());

        spec().withCsrf().build()
                .cookie("mfa_pending", pendingFor(user)) // a VERIFY ticket
                .when().post(ENDPOINT)
                .then()
                .statusCode(401)
                .body("type", endsWith("/problems/invalid-token"));
    }

    @Test
    void noPendingCookie_returns401() {
        spec().withCsrf().build()
                .when().post(ENDPOINT)
                .then()
                .statusCode(401)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
    }

    @Test
    void withoutCsrf_returns403() {
        spec().build()
                .cookie("mfa_pending", pendingFor(maintainer()))
                .when().post(ENDPOINT)
                .then()
                .statusCode(403)
                .body("type", endsWith("/problems/csrf-token-invalid"));
    }
}
