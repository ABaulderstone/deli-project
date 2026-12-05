package com.deli.backend.config;

import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;

/**
 * CORS is checked by the browser, so RestAssured never enforces it. These tests send the headers a
 * browser would and assert the server's answer. The allowed origin comes from application-test.yml
 * ({@code https://crm.deli.test}).
 *
 * <p>A rejected CORS request gets Spring's plain-text "Invalid CORS request" 403, not a problem
 * detail: the CORS filter answers before our error handling runs. That's fine because no browser
 * script ever sees the body.
 */
class CorsIT extends IntegrationTestSuite {

    private static final String ALLOWED_ORIGIN = "https://crm.deli.test";
    private static final String FOREIGN_ORIGIN = "https://evil.example";
    private static final String ENDPOINT = "/categories";

    @Autowired
    public CorsIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @Nested
    class Preflight {

        @Test
        void allowedOrigin_returns200WithCredentialedCorsHeaders() {
            spec()
                    .build()
                    .header("Origin", ALLOWED_ORIGIN)
                    .header("Access-Control-Request-Method", "PATCH")
                    .header("Access-Control-Request-Headers", "content-type, x-xsrf-token")
                    .when().options(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .header("Access-Control-Allow-Origin", equalTo(ALLOWED_ORIGIN))
                    .header("Access-Control-Allow-Credentials", equalTo("true"))
                    .header("Access-Control-Allow-Methods", containsStringIgnoringCase("PATCH"))
                    .header("Access-Control-Allow-Headers", containsStringIgnoringCase("x-xsrf-token"));
        }

        @Test
        void foreignOrigin_returns403WithoutCorsHeaders() {
            spec()
                    .build()
                    .header("Origin", FOREIGN_ORIGIN)
                    .header("Access-Control-Request-Method", "PATCH")
                    .when().options(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .header("Access-Control-Allow-Origin", nullValue());
        }

        @Test
        void allowedOriginWithUnlistedHeader_returns403() {
            spec()
                    .build()
                    .header("Origin", ALLOWED_ORIGIN)
                    .header("Access-Control-Request-Method", "POST")
                    .header("Access-Control-Request-Headers", "x-not-allowed")
                    .when().options(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .header("Access-Control-Allow-Origin", nullValue());
        }
    }

    @Nested
    class ActualRequest {

        @Test
        void allowedOrigin_responseCarriesCorsHeaders() {
            spec().withJwt(getTestFixture().getUserFactory().create())
                    .build()
                    .header("Origin", ALLOWED_ORIGIN)
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(200)
                    .header("Access-Control-Allow-Origin", equalTo(ALLOWED_ORIGIN))
                    .header("Access-Control-Allow-Credentials", equalTo("true"));
        }

        @Test
        void foreignOrigin_returns403() {
            spec().withJwt(getTestFixture().getUserFactory().create())
                    .build()
                    .header("Origin", FOREIGN_ORIGIN)
                    .when().get(ENDPOINT)
                    .then()
                    .statusCode(403)
                    .header("Access-Control-Allow-Origin", nullValue());
        }
    }
}
