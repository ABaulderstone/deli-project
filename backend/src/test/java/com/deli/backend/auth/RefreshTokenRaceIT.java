package com.deli.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.user.entities.User;

import io.restassured.response.Response;

/**
 * Two requests refreshing with the same token at the same moment, which is what two CRM tabs do
 * when their access tokens expire together. Exactly one must win, and the other must get a plain
 * 401 without revoking anything (before the fix, both could win, or the loser could end every
 * session).
 *
 * <p>Whichever way the requests interleave (both read before either updates, or one finishes
 * first), the observable result must be the same. That's why this is safe to assert without
 * controlling the timing. Repeated to give real interleavings a chance to happen.
 */
class RefreshTokenRaceIT extends IntegrationTestSuite {

    private static final String PASSWORD = "Password123!";

    @Autowired
    public RefreshTokenRaceIT(TestFixture testFixture, JwtService jwtService,
            CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private String loginRefreshToken() {
        User user = getTestFixture().getUserFactory()
                .create(UserFactoryOptions.builder().rawPassword(PASSWORD).build());
        return spec().withCsrf()
                .build()
                .body(Map.of("email", user.getEmail(), "password", PASSWORD))
                .when().post("/auth/login")
                .then().statusCode(200)
                .extract().cookie("refresh_token");
    }

    private Response refresh(String refreshToken) {
        return spec().withCsrf().build().cookie("refresh_token", refreshToken).when().post("/auth/refresh");
    }

    @RepeatedTest(5)
    void concurrentRefreshes_exactlyOneWinsAndNothingIsRevoked() throws Exception {
        String refreshToken = loginRefreshToken();
        CountDownLatch start = new CountDownLatch(1);
        Callable<Response> attempt = () -> {
            start.await();
            return refresh(refreshToken);
        };

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Response>> futures = List.of(pool.submit(attempt), pool.submit(attempt));
            start.countDown();
            List<Response> responses = List.of(futures.get(0).get(30, TimeUnit.SECONDS),
                    futures.get(1).get(30, TimeUnit.SECONDS));

            List<Response> winners = responses.stream().filter(r -> r.statusCode() == 200).toList();
            List<Response> losers = responses.stream().filter(r -> r.statusCode() != 200).toList();

            assertThat(winners).as("exactly one refresh succeeds").hasSize(1);
            assertThat(losers).singleElement().satisfies(loser -> {
                assertThat(loser.statusCode()).isEqualTo(401);
                assertThat(loser.jsonPath().getString("type")).endsWith("/problems/invalid-token");
            });

            // the loser revoked nothing: the winner's new token keeps the session alive
            String winnersToken = winners.get(0).getCookie("refresh_token");
            assertThat(refresh(winnersToken).statusCode()).isEqualTo(200);
        } finally {
            pool.shutdownNow();
        }
    }
}
