package com.deli.backend.common;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.auth.JwtService;
import com.deli.backend.common.factory.auth.AccessTokenFactory;
import com.deli.backend.user.entities.User;

import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

public class RequestBuilder {

    private final RequestSpecBuilder requestSpecBuilder;
    private final JwtService jwtService;
    private final AccessTokenFactory accessTokenFactory;
    private final CsrfTokenRepository csrfTokenRepository;

    public RequestBuilder(JwtService jwtService, AccessTokenFactory accessTokenFactory,
            CsrfTokenRepository csrfTokenRepository, int port, String baseUri) {
        this.jwtService = jwtService;
        this.accessTokenFactory = accessTokenFactory;
        this.csrfTokenRepository = csrfTokenRepository;
        this.requestSpecBuilder = new RequestSpecBuilder()
                .setPort(port)
                .setBaseUri(baseUri)
                .setContentType(ContentType.JSON);
    }

    public RequestBuilder withCsrf() {
        CsrfToken token = this.csrfTokenRepository.generateToken(new MockHttpServletRequest());
        requestSpecBuilder
                .addCookie("XSRF-TOKEN", token.getToken())
                .addHeader("X-XSRF-TOKEN", token.getToken());
        return this;
    }

    public RequestBuilder withJwt(User user) {

        String accessToken = this.jwtService.generateAccessToken(user);
        requestSpecBuilder.addCookie("access_token", accessToken);
        return this;
    }

    public RequestBuilder withExpiredJwt(User user) {
        requestSpecBuilder.addCookie("access_token", this.accessTokenFactory.createExpired(user));
        return this;
    }

    /** A validly signed JWT whose role claim is {@code role}, which need not be a real {@code Role}. */
    public RequestBuilder withJwtForRole(String role) {
        requestSpecBuilder.addCookie("access_token", this.accessTokenFactory.createWithRole(role));
        return this;
    }

    public RequestBuilder withInvalidJwt() {
        requestSpecBuilder.addCookie("access_token", "not-a-valid-jwt");
        return this;
    }

    public RequestSpecification build() {
        return RestAssured.given(this.requestSpecBuilder.build());
    }
}