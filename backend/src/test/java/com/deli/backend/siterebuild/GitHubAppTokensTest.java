package com.deli.backend.siterebuild;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.URI;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;

class GitHubAppTokensTest {

    private static final Instant NOW = Instant.parse("2026-12-15T09:00:00Z");
    private static KeyPair keys;

    private final AtomicReference<Instant> now = new AtomicReference<>(NOW);
    private MockRestServiceServer server;
    private GitHubAppTokens tokens;

    @BeforeAll
    static void generateKeys() throws NoSuchAlgorithmException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keys = generator.generateKeyPair();
    }

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = SiteRebuildConfiguration.gitHubClient(GitHubTestProperties.properties());
        server = MockRestServiceServer.bindTo(builder).build();
        Clock clock = new Clock() {
            @Override
            public Instant instant() {
                return now.get();
            }

            @Override
            public java.time.ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }
        };
        tokens = new GitHubAppTokens(builder.build(), "12345", "678", keys.getPrivate(), clock);
    }

    static String pkcs8Pem(KeyPair pair) {
        String body = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(pair.getPrivate().getEncoded());
        return "-----BEGIN PRIVATE KEY-----\n" + body + "\n-----END PRIVATE KEY-----\n";
    }

    private void expectTokenExchange(String token, Instant expiresAt) {
        server.expect(requestTo(URI.create("https://api.github.test/app/installations/678/access_tokens")))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Accept", "application/vnd.github+json"))
                .andExpect(request -> {
                    String auth = request.getHeaders().getFirst("Authorization");
                    assertThat(auth).startsWith("Bearer ");
                    // the app JWT is signed with the App's key
                    Jwts.parser().verifyWith(keys.getPublic()).clock(() -> java.util.Date.from(now.get())).build()
                            .parseSignedClaims(auth.substring("Bearer ".length()));
                })
                .andRespond(withSuccess("{\"token\":\"" + token + "\",\"expires_at\":\"" + expiresAt + "\"}",
                        MediaType.APPLICATION_JSON));
    }

    @Test
    void appJwt_isRs256WithIssuerAndBackdatedShortLifetime() {
        Claims claims = Jwts.parser().verifyWith(keys.getPublic()).clock(() -> java.util.Date.from(NOW)).build()
                .parseSignedClaims(tokens.appJwt(NOW)).getPayload();

        assertThat(claims.getIssuer()).isEqualTo("12345");
        assertThat(claims.getIssuedAt().toInstant()).isEqualTo(NOW.minusSeconds(60));
        assertThat(claims.getExpiration().toInstant()).isEqualTo(NOW.plus(Duration.ofMinutes(9)));
    }

    @Test
    void token_reusedUntilFiveMinutesBeforeItExpires() {
        expectTokenExchange("ghs_first", NOW.plus(Duration.ofHours(1)));

        assertThat(tokens.token()).isEqualTo("ghs_first");
        now.set(NOW.plus(Duration.ofMinutes(54)));
        assertThat(tokens.token()).isEqualTo("ghs_first");
        server.verify();
    }

    @Test
    void token_nearExpiry_isExchangedAgain() {
        Instant later = NOW.plus(Duration.ofMinutes(55));
        expectTokenExchange("ghs_first", NOW.plus(Duration.ofHours(1)));
        expectTokenExchange("ghs_second", later.plus(Duration.ofHours(1)));
        assertThat(tokens.token()).isEqualTo("ghs_first");

        now.set(later);

        assertThat(tokens.token()).isEqualTo("ghs_second");
        server.verify();
    }

    @Test
    void parsePrivateKey_pkcs8Pem_readsTheKey() {
        assertThat(GitHubAppTokens.parsePrivateKey(pkcs8Pem(keys)).getEncoded()).isEqualTo(keys.getPrivate().getEncoded());
    }

    @Test
    void parsePrivateKey_oneLineWithLiteralNewlines_readsTheKey() {
        String oneLine = pkcs8Pem(keys).replace("\n", "\\n");

        assertThat(GitHubAppTokens.parsePrivateKey(oneLine).getEncoded()).isEqualTo(keys.getPrivate().getEncoded());
    }

    @Test
    void parsePrivateKey_pkcs1AsGitHubDownloadsIt_failsWithTheConvertCommand() {
        String pkcs1 = "-----BEGIN RSA PRIVATE KEY-----\nMIIEow==\n-----END RSA PRIVATE KEY-----\n";

        assertThatThrownBy(() -> GitHubAppTokens.parsePrivateKey(pkcs1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PKCS#1")
                .hasMessageContaining("openssl pkcs8 -topk8 -nocrypt");
    }

    @Test
    void parsePrivateKey_notAPem_fails() {
        assertThatThrownBy(() -> GitHubAppTokens.parsePrivateKey("not a key"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("isn't a PEM private key");
    }
}
