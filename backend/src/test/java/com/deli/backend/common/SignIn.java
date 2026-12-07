package com.deli.backend.common;

import java.util.Map;

import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

/**
 * A real session from {@code POST /auth/login}, for tests that need refresh tokens (which
 * {@code withJwt} doesn't give): {@code SignIn.as(spec().withCsrf().build(), email, password)}.
 * Then send {@link #cookies} with a request, or {@link #refresh} to see whether the session is still
 * alive.
 */
public record SignIn(String accessToken, String refreshToken) {

    public static SignIn as(RequestSpecification spec, String email, String password) {
        Response response = spec
                .body(Map.of("email", email, "password", password))
                .when().post("/auth/login")
                .then()
                .statusCode(200)
                .extract()
                .response();
        return new SignIn(response.getCookie("access_token"), response.getCookie("refresh_token"));
    }

    /** Adds this session's cookies to a request. */
    public RequestSpecification cookies(RequestSpecification spec) {
        return spec.cookie("access_token", accessToken).cookie("refresh_token", refreshToken);
    }

    /** {@code POST /auth/refresh} with this session's refresh token; 200 while it's alive. */
    public Response refresh(RequestSpecification csrfSpec) {
        return csrfSpec.cookie("refresh_token", refreshToken).when().post("/auth/refresh");
    }
}
