package com.deli.backend.siterebuild;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

import io.jsonwebtoken.Jwts;

/**
 * Installation tokens for the GitHub App the API signs in as. GitHub's flow: sign a short JWT with
 * the App's private key (RS256, at most 10 minutes), exchange it for an installation token (valid
 * an hour), and send that as the bearer token. Tokens are reused until 5 minutes before they
 * expire.
 */
class GitHubAppTokens {

    static final Duration JWT_LIFETIME = Duration.ofMinutes(9);
    /** GitHub's advice: backdate {@code iat} a little, in case the clocks differ. */
    static final Duration CLOCK_ALLOWANCE = Duration.ofSeconds(60);
    static final Duration REFRESH_BEFORE_EXPIRY = Duration.ofMinutes(5);

    private final RestClient http;
    private final String appId;
    private final String installationId;
    private final PrivateKey privateKey;
    private final Clock clock;

    private String token;
    private Instant expiresAt;

    GitHubAppTokens(RestClient http, String appId, String installationId, PrivateKey privateKey, Clock clock) {
        this.http = http;
        this.appId = appId;
        this.installationId = installationId;
        this.privateKey = privateKey;
        this.clock = clock;
    }

    synchronized String token() {
        Instant now = clock.instant();
        if (token != null && now.isBefore(expiresAt.minus(REFRESH_BEFORE_EXPIRY))) {
            return token;
        }
        Map<?, ?> body = http.post()
                .uri("/app/installations/{id}/access_tokens", installationId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + appJwt(now))
                .retrieve()
                .body(Map.class);
        if (body == null || !(body.get("token") instanceof String value)
                || !(body.get("expires_at") instanceof String expiry)) {
            throw new IllegalStateException("GitHub's installation token response had no token or expiry");
        }
        token = value;
        expiresAt = Instant.parse(expiry);
        return token;
    }

    String appJwt(Instant now) {
        return Jwts.builder()
                .issuer(appId)
                .issuedAt(Date.from(now.minus(CLOCK_ALLOWANCE)))
                .expiration(Date.from(now.plus(JWT_LIFETIME)))
                .signWith(privateKey, Jwts.SIG.RS256)
                .compact();
    }

    /**
     * Reads a PKCS#8 PEM ({@code -----BEGIN PRIVATE KEY-----}). Literal {@code \n} sequences are
     * accepted, since an env var may carry the key on one line. GitHub downloads keys as PKCS#1
     * ({@code BEGIN RSA PRIVATE KEY}), which the JDK can't read: that fails with the command that
     * converts it.
     */
    static PrivateKey parsePrivateKey(String pem) {
        String text = pem.replace("\\n", "\n").trim();
        if (text.contains("BEGIN RSA PRIVATE KEY")) {
            throw new IllegalStateException("app.site-rebuild.github.private-key is a PKCS#1 key (as GitHub downloads it). "
                    + "Convert it to PKCS#8 first: openssl pkcs8 -topk8 -nocrypt -in github-app.pem -out github-app.pkcs8.pem");
        }
        if (!text.contains("BEGIN PRIVATE KEY")) {
            throw new IllegalStateException("app.site-rebuild.github.private-key isn't a PEM private key "
                    + "(expected -----BEGIN PRIVATE KEY-----)");
        }
        String base64 = text
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        try {
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)));
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException("app.site-rebuild.github.private-key couldn't be read as an RSA key", ex);
        }
    }
}
