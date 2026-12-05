package com.deli.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.SetCookieHeaders;
import com.deli.backend.common.TestFixture;

import io.restassured.response.Response;

/**
 * GET /auth/csrf: the CRM's startup call to make sure it holds an XSRF-TOKEN cookie, including on
 * logged-out pages. Anonymous, GET-only, 204.
 */
class GetCsrfIT extends IntegrationTestSuite {

    private static final String ENDPOINT = "/auth/csrf";

    @Autowired
    public GetCsrfIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @Nested
    class WithoutXsrfCookie {

        @Test
        void anonymous_returns204AndIssuesTheCsrfCookie() {
            Response response = spec().build().when().get(ENDPOINT);

            assertThat(response.statusCode()).isEqualTo(204);
            assertThat(response.asString()).isEmpty();
            assertThat(SetCookieHeaders.attributes(response, "XSRF-TOKEN"))
                    .contains("Domain=deli.test", "Secure", "SameSite=Strict")
                    .doesNotContain("HttpOnly"); // the CRM must read it from JavaScript
        }

        @Test
        void issuedToken_isAcceptedOnAnAnonymousWrite() {
            String token = spec().build().when().get(ENDPOINT).getCookie("XSRF-TOKEN");

            // logout is anonymous-friendly and CSRF-protected: a good probe for "the token works"
            spec()
                    .build()
                    .cookie("XSRF-TOKEN", token)
                    .header("X-XSRF-TOKEN", token)
                    .when().post("/auth/logout")
                    .then()
                    .statusCode(200);
        }
    }

    @Nested
    class WithXsrfCookie {

        @Test
        void returns204AndKeepsTheExistingToken() {
            String token = spec().build().when().get(ENDPOINT).getCookie("XSRF-TOKEN");

            Response response = spec().build().cookie("XSRF-TOKEN", token).when().get(ENDPOINT);

            assertThat(response.statusCode()).isEqualTo(204);
            // no new cookie: the token is stable, so concurrent requests never race a rotation
            assertThat(response.headers().getValues("Set-Cookie"))
                    .noneMatch(header -> header.startsWith("XSRF-TOKEN="));
        }
    }

    @Nested
    class OtherMethods {

        @Test
        void anonymousPost_isNotOpen() {
            // only GET is permitAll: other methods fall through to deny-by-default
            spec().withCsrf()
                    .build()
                    .when().post(ENDPOINT)
                    .then()
                    .statusCode(401);
        }
    }
}
