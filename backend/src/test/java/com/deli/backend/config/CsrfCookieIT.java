package com.deli.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.SetCookieHeaders;
import com.deli.backend.common.TestFixture;

import io.restassured.response.Response;

/**
 * The CRM (crm.*) has to read the XSRF-TOKEN cookie set by the API (api.*) and echo it back in
 * X-XSRF-TOKEN. The other tests set that header directly, so only this test checks the cookie the
 * browser actually receives. application-test.yml sets {@code app.cookies.csrf-domain: deli.test}.
 */
class CsrfCookieIT extends IntegrationTestSuite {

    @Autowired
    public CsrfCookieIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    @Test
    void xsrfCookie_isScopedToParentDomainSecureStrictAndReadableByScript() {
        // no XSRF-TOKEN cookie sent, so CsrfCookieFilter makes the server issue one
        Response response = spec().withJwt(getTestFixture().getUserFactory().create())
                .build()
                .when().get("/users/current");

        assertThat(response.statusCode()).isEqualTo(200);
        List<String> attributes = SetCookieHeaders.attributes(response, "XSRF-TOKEN");
        assertThat(attributes)
                .contains("Domain=deli.test", "Secure", "SameSite=Strict")
                // the SPA must read it from JavaScript
                .doesNotContain("HttpOnly");
    }
}
