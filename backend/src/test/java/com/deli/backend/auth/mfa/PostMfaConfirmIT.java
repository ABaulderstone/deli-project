package com.deli.backend.auth.mfa;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.auth.UserMfaFactory;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

import io.restassured.response.Response;

class PostMfaConfirmIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/auth/mfa/confirm";
    private static final String PASSWORD = "Password1!";

    @Autowired
    public PostMfaConfirmIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User maintainer() {
        return getTestFixture().getUserFactory().create(
                UserFactoryOptions.builder().rawPassword(PASSWORD).role(Role.MAINTAINER).build());
    }

    private String login(User user) {
        return spec().build()
                .body(Map.of("email", user.getEmail(), "password", PASSWORD))
                .when().post("/auth/login")
                .then().statusCode(200)
                .extract().cookie("mfa_pending");
    }

    /** POST /auth/mfa/setup; returns the secret, as the authenticator app would read it. */
    private byte[] startSetup(String pending) {
        String secret = spec().withCsrf().build().cookie("mfa_pending", pending)
                .when().post("/auth/mfa/setup")
                .then().statusCode(200)
                .extract().path("secret");
        return Base32.decode(secret);
    }

    private Response confirm(String pending, String code) {
        return spec().withCsrf().build()
                .cookie("mfa_pending", pending)
                .body(Map.of("code", code))
                .when().post(ENDPOINT);
    }

    @Test
    void codeFromTheApp_turnsTwoFactorOn_signsIn_andReturnsTenRecoveryCodes() {
        User user = maintainer();
        String pending = login(user);
        byte[] secret = startSetup(pending);

        Response response = confirm(pending, UserMfaFactory.currentCode(secret));

        response.then()
                .statusCode(200)
                .body(matchesJsonSchemaInClasspath("schemas/recovery-codes.json"));
        assertThat(response.cookie("access_token")).isNotBlank();
        assertThat(getTestFixture().getUserMfaFactory().find(user.getId()).isEnabled()).isTrue();
        assertThat(getTestFixture().getUserMfaFactory().unusedRecoveryCodes(user.getId())).isEqualTo(10);

        // from now on, signing in asks for a code
        spec().build()
                .body(Map.of("email", user.getEmail(), "password", PASSWORD))
                .when().post("/auth/login")
                .then().body("status", equalTo("MFA_REQUIRED"));
    }

    @Test
    void aReturnedRecoveryCode_works_atTheNextSignIn() {
        User user = maintainer();
        String pending = login(user);
        byte[] secret = startSetup(pending);
        List<String> codes = confirm(pending, UserMfaFactory.currentCode(secret)).path("recoveryCodes");

        spec().withCsrf().build()
                .cookie("mfa_pending", login(user))
                .body(Map.of("code", codes.get(3)))
                .when().post("/auth/mfa/verify")
                .then().statusCode(200).body("status", equalTo("SIGNED_IN"));
    }

    @Test
    void wrongCode_returns400_andLeavesTwoFactorOff() {
        User user = maintainer();
        String pending = login(user);
        byte[] secret = startSetup(pending);

        confirm(pending, UserMfaFactory.wrongCode(secret))
                .then()
                .statusCode(400)
                .body(matchesJsonSchemaInClasspath("schemas/validation-problem.json"))
                .body("errors", hasKey("code"));

        assertThat(getTestFixture().getUserMfaFactory().find(user.getId()).isEnabled()).isFalse();
    }

    @Test
    void beforeSetupStarted_returns409() {
        confirm(login(maintainer()), "123456")
                .then()
                .statusCode(409)
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/conflict"));
    }

    @Test
    void noPendingCookie_returns401() {
        spec().withCsrf().build()
                .body(Map.of("code", "123456"))
                .when().post(ENDPOINT)
                .then().statusCode(401);
    }
}
