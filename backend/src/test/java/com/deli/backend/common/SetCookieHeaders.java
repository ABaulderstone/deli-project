package com.deli.backend.common;

import java.util.Arrays;
import java.util.List;

import io.restassured.response.Response;

/**
 * Reads raw {@code Set-Cookie} headers, so tests can assert attributes (Secure, HttpOnly, SameSite,
 * Domain) exactly as the browser receives them, including attributes that are absent.
 */
public final class SetCookieHeaders {

    private SetCookieHeaders() {
    }

    /** The full {@code Set-Cookie} header value for {@code name}; fails if it wasn't set exactly once. */
    public static String find(Response response, String name) {
        List<String> matches = response.headers().getValues("Set-Cookie").stream()
                .filter(header -> header.startsWith(name + "="))
                .toList();
        if (matches.size() != 1) {
            throw new AssertionError("Expected exactly one Set-Cookie for '" + name + "' but found: " + matches);
        }
        return matches.get(0);
    }

    /** The cookie's attributes (everything after {@code name=value}), trimmed, e.g. {@code ["Path=/", "Secure"]}. */
    public static List<String> attributes(Response response, String name) {
        String[] parts = find(response, name).split(";");
        return Arrays.stream(parts).skip(1).map(String::strip).toList();
    }
}
