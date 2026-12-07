package com.deli.backend.user;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.RefreshTokenRepository;
import com.deli.backend.auth.TokenUtils;
import com.deli.backend.auth.entities.RevocationReason;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.SignIn;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

class PostUsersMeSessionsRevokeOthersIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/users/me/sessions/revoke-others";
    private static final String PASSWORD = "Current-pass1!";

    private final RefreshTokenRepository refreshTokens;

    @Autowired
    public PostUsersMeSessionsRevokeOthersIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository, RefreshTokenRepository refreshTokens) {
        super(testFixture, jwtService, csrfTokenRepository);
        this.refreshTokens = refreshTokens;
    }

    private User user() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().rawPassword(PASSWORD).build());
    }

    private SignIn signIn(User user) {
        return SignIn.as(spec().withCsrf().build(), user.getEmail(), PASSWORD);
    }

    @Nested
    class WithValidSession {

        @Test
        void returns204AndEndsEveryOtherSessionButThisOne() {
            User user = user();
            SignIn thisDevice = signIn(user);
            SignIn laptop = signIn(user);
            SignIn phone = signIn(user);
            // someone else's session is untouched
            User other = user();
            SignIn othersSession = signIn(other);

            thisDevice.cookies(spec().withCsrf().build()).when().post(ENDPOINT).then().statusCode(204);

            thisDevice.refresh(spec().withCsrf().build()).then().statusCode(200);
            laptop.refresh(spec().withCsrf().build()).then().statusCode(401)
                    .body("type", endsWith("/problems/invalid-token"));
            phone.refresh(spec().withCsrf().build()).then().statusCode(401);
            othersSession.refresh(spec().withCsrf().build()).then().statusCode(200);
            assertThat(refreshTokens.findByTokenHash(TokenUtils.hash(laptop.refreshToken())).orElseThrow()
                    .getRevokedReason()).isEqualTo(RevocationReason.SIGNED_OUT_ELSEWHERE);
        }

        @Test
        void withoutCsrf_returns403CsrfTokenInvalid() {
            signIn(user()).cookies(spec().build()).when().post(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .body("type", endsWith("/problems/csrf-token-invalid"));
        }
    }

    @Nested
    class WithValidJwtButNoRefreshCookie {

        @Test
        void endsEverySession() {
            User user = user();
            SignIn session = signIn(user);

            spec().withJwt(user).withCsrf().build().when().post(ENDPOINT).then().statusCode(204);

            session.refresh(spec().withCsrf().build()).then().statusCode(401);
        }
    }

    @Nested
    class WithoutJwt {

        @Test
        void returns401() {
            spec().withCsrf().build().when().post(ENDPOINT)
                    .then()
                    .statusCode(401)
                    .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"));
        }
    }
}
