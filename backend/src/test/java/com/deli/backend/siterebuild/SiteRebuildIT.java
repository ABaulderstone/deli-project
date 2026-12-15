package com.deli.backend.siterebuild;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.deli.backend.auth.JwtService;
import com.deli.backend.auth.Role;
import com.deli.backend.common.IntegrationTestSuite;
import com.deli.backend.common.TestFixture;
import com.deli.backend.common.factory.user.UserFactoryOptions;
import com.deli.backend.product.entities.Product;
import com.deli.backend.user.entities.User;

/**
 * The rebuild switched on, with the GitHub call mocked: a committed catalogue write dispatches
 * (after commit, on the rebuild thread, hence the timeouts), and a rejected one doesn't. Its own
 * class because the property and {@code @MockitoBean} give it its own Spring context.
 */
@TestPropertySource(properties = {
        "app.site-rebuild.enabled=true",
        "app.site-rebuild.repository=example-owner/example-repo",
        "app.site-rebuild.ref=develop",
        "app.site-rebuild.github.app-id=12345",
        "app.site-rebuild.github.installation-id=678",
        "app.site-rebuild.github.private-key=unused: GitHub calls are mocked",
        // one listener serves the whole class, so one test's dispatch mustn't throttle the next
        "app.site-rebuild.throttle=0s",
})
class SiteRebuildIT extends IntegrationTestSuite {

    private static final long ASYNC_WAIT_MS = 5_000;

    @MockitoBean
    private GitHubActions actions;

    @Autowired
    public SiteRebuildIT(TestFixture testFixture, JwtService jwtService, CsrfTokenRepository csrfTokenRepository) {
        super(testFixture, jwtService, csrfTokenRepository);
    }

    private User editor() {
        return getTestFixture().getUserFactory().create(UserFactoryOptions.builder().role(Role.EDITOR).build());
    }

    private static Map<String, Object> day(DayOfWeek day, String opens, String closes) {
        Map<String, Object> entry = new HashMap<>(); // allows null values, unlike Map.of
        entry.put("day", day.name());
        entry.put("opens", opens);
        entry.put("closes", closes);
        return entry;
    }

    private static List<Map<String, Object>> week() {
        return Arrays.stream(DayOfWeek.values())
                .map(day -> day == DayOfWeek.SUNDAY ? day(day, null, null) : day(day, "09:00", "17:00"))
                .toList();
    }

    @Test
    void putShopHours_committed_requestsOneRebuild() {
        spec().withJwt(editor()).withCsrf().build()
                .body(Map.of("days", week()))
                .when().put("/shop/hours")
                .then().statusCode(200);

        verify(actions, timeout(ASYNC_WAIT_MS).times(1)).dispatch(SiteChanges.OPENING_HOURS + " changed");
    }

    @Test
    void putShopHours_rejected_requestsNothing() {
        spec().withJwt(editor()).withCsrf().build()
                .body(Map.of("days", week().subList(0, 6)))
                .when().put("/shop/hours")
                .then().statusCode(400);

        verify(actions, after(1_000).never()).dispatch(anyString());
    }

    @Test
    void patchProduct_committed_requestsARebuild() {
        Product product = getTestFixture().getProductFactory().create();

        spec().withJwt(editor()).withCsrf().build()
                .body(Map.of("description", "Aged for twelve months"))
                .when().patch("/products/{id}", product.getId())
                .then().statusCode(200);

        verify(actions, timeout(ASYNC_WAIT_MS).times(1)).dispatch(SiteChanges.PRODUCT + " changed");
    }

    @Test
    void postSiteBuild_buildsStraightAwayAndAnswers202() {
        spec().withJwt(editor()).withCsrf().build()
                .when().post("/site/build")
                .then().statusCode(202)
                .body(matchesJsonSchemaInClasspath("schemas/site-publish.json"));

        verify(actions).dispatch(GitHubSiteBuilds.PUBLISH_NOW_REASON, 0);
    }

    @Test
    void postSiteBuild_gitHubRefuses_answers503AndSaysChangesStillGoLive() {
        doThrow(new IllegalStateException("422 from GitHub")).when(actions).dispatch(GitHubSiteBuilds.PUBLISH_NOW_REASON, 0);

        spec().withJwt(editor()).withCsrf().build()
                .when().post("/site/build")
                .then().statusCode(503)
                .contentType("application/problem+json")
                .body(matchesJsonSchemaInClasspath("schemas/problem-detail.json"))
                .body("type", endsWith("/problems/service-unavailable"))
                .body("detail", containsString("on their own"));
    }

    @Test
    void getSiteBuild_readsTheStatusFromGitHub() {
        when(actions.delayMinutes()).thenReturn(5);
        when(actions.recentRuns()).thenReturn(List.of());

        spec().withJwt(editor()).build()
                .when().get("/site/build")
                .then().statusCode(200)
                .body(matchesJsonSchemaInClasspath("schemas/site-build.json"))
                .body("enabled", equalTo(true))
                .body("state", equalTo("IDLE"));
    }
}
