package com.deli.backend.auth;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.deli.backend.auth.mfa.MfaPendingTokens;
import com.deli.backend.config.CookieProperties;

import jakarta.servlet.http.HttpServletResponse;

/**
 * The auth cookies, all {@code HttpOnly}, {@code SameSite=Strict} and host-only (no Domain): only
 * api.* ever receives them, never sibling subdomains.
 * <ul>
 * <li>{@code access_token} (15 min) and {@code refresh_token} (7 days): the session.</li>
 * <li>{@code mfa_pending} (5 min, path {@code /auth/mfa}): between the maintainer's password and
 * code steps. Sent only to the two-factor endpoints, and cleared once signed in.</li>
 * </ul>
 */
@Component
public class AuthCookies {

    public static final String ACCESS = "access_token";
    public static final String REFRESH = "refresh_token";
    private static final String MFA_PATH = "/auth/mfa";

    private final CookieProperties properties;

    public AuthCookies(CookieProperties properties) {
        this.properties = properties;
    }

    public void setSession(HttpServletResponse response, String accessToken, String refreshToken) {
        add(response, build(ACCESS, accessToken, "/", Duration.ofMinutes(15)));
        add(response, build(REFRESH, refreshToken, "/", Duration.ofDays(7)));
    }

    public void clearSession(HttpServletResponse response) {
        add(response, build(ACCESS, "", "/", Duration.ZERO));
        add(response, build(REFRESH, "", "/", Duration.ZERO));
    }

    public void setMfaPending(HttpServletResponse response, String token) {
        add(response, build(MfaPendingTokens.COOKIE, token, MFA_PATH, MfaPendingTokens.TTL));
    }

    public void clearMfaPending(HttpServletResponse response) {
        add(response, build(MfaPendingTokens.COOKIE, "", MFA_PATH, Duration.ZERO));
    }

    private String build(String name, String value, String path, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(properties.secure())
                .sameSite("Strict")
                .path(path)
                .maxAge(maxAge)
                .build()
                .toString();
    }

    private static void add(HttpServletResponse response, String cookie) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie);
    }
}
