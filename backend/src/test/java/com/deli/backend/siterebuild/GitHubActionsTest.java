package com.deli.backend.siterebuild;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.URI;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@ExtendWith(MockitoExtension.class)
class GitHubActionsTest {

    private static final URI DISPATCH_URL = URI.create(
            "https://api.github.test/repos/example-owner/example-repo/actions/workflows/deploy-storefront.yml/dispatches");

    @Mock
    private GitHubAppTokens tokens;

    private MockRestServiceServer server;
    private RestClient http;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = SiteRebuildConfiguration.gitHubClient(GitHubTestProperties.properties());
        server = MockRestServiceServer.bindTo(builder).build();
        http = builder.build();
    }

    private GitHubActions actions(String repository) {
        return new GitHubActions(http, tokens, repository, "deploy-storefront.yml", "develop", 5);
    }

    @Test
    void dispatch_postsTheRefDelayAndReasonWithTheInstallationToken() {
        when(tokens.token()).thenReturn("ghs_token");
        server.expect(requestTo(DISPATCH_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer ghs_token"))
                .andExpect(header("Accept", "application/vnd.github+json"))
                .andExpect(header("X-GitHub-Api-Version", "2022-11-28"))
                .andExpect(content().json(
                        "{\"ref\":\"develop\",\"inputs\":{\"delay_minutes\":\"5\",\"reason\":\"opening hours changed\"}}", true))
                .andRespond(withNoContent());

        actions("example-owner/example-repo").dispatch(SiteChanges.OPENING_HOURS + " changed");

        server.verify();
    }

    @Test
    void dispatch_gitHubRefuses_throws() {
        when(tokens.token()).thenReturn("ghs_token");
        server.expect(requestTo(DISPATCH_URL)).andRespond(withStatus(HttpStatus.UNPROCESSABLE_CONTENT));

        assertThatThrownBy(() -> actions("example-owner/example-repo").dispatch(SiteChanges.PRODUCT))
                .isInstanceOf(HttpClientErrorException.class);
    }

    @Test
    void constructor_repositoryNotOwnerSlashName_fails() {
        assertThatThrownBy(() -> actions("just-a-name"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("owner/name");
    }

    @Test
    void recentRuns_readsTheBranchsRunsNewestFirst() {
        when(tokens.token()).thenReturn("ghs_token");
        server.expect(requestTo(URI.create("https://api.github.test/repos/example-owner/example-repo/actions/workflows/"
                + "deploy-storefront.yml/runs?branch=develop&per_page=20")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer ghs_token"))
                .andRespond(withSuccess("""
                        {"total_count": 2, "workflow_runs": [
                          {"id": 30, "event": "workflow_dispatch", "status": "in_progress", "conclusion": null,
                           "created_at": "2026-12-15T09:20:00Z", "display_title": "Rebuild: banner changed"},
                          {"id": 29, "event": "push", "status": "completed", "conclusion": "success",
                           "created_at": "2026-12-15T09:00:00Z"}
                        ]}""", MediaType.APPLICATION_JSON));

        List<GitHubActions.WorkflowRun> runs = actions("example-owner/example-repo").recentRuns();

        assertThat(runs).containsExactly(
                new GitHubActions.WorkflowRun(30, "workflow_dispatch", "in_progress", null,
                        Instant.parse("2026-12-15T09:20:00Z")),
                new GitHubActions.WorkflowRun(29, "push", "completed", "success",
                        Instant.parse("2026-12-15T09:00:00Z")));
    }

    @Test
    void jobs_readsNamesStatesAndTimes() {
        when(tokens.token()).thenReturn("ghs_token");
        server.expect(requestTo(URI.create(
                "https://api.github.test/repos/example-owner/example-repo/actions/runs/30/jobs")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"total_count": 2, "jobs": [
                          {"name": "Wait for more changes", "status": "in_progress", "conclusion": null,
                           "started_at": "2026-12-15T09:20:05Z", "completed_at": null},
                          {"name": "Deploy to staging", "status": "queued", "conclusion": null,
                           "started_at": null, "completed_at": null}
                        ]}""", MediaType.APPLICATION_JSON));

        List<GitHubActions.WorkflowJob> jobs = actions("example-owner/example-repo").jobs(30);

        assertThat(jobs).containsExactly(
                new GitHubActions.WorkflowJob("Wait for more changes", "in_progress", null,
                        Instant.parse("2026-12-15T09:20:05Z"), null),
                new GitHubActions.WorkflowJob("Deploy to staging", "queued", null, null, null));
    }

    @Test
    void dispatch_withNoDelay_sendsZero() {
        when(tokens.token()).thenReturn("ghs_token");
        server.expect(requestTo(DISPATCH_URL))
                .andExpect(content().json(
                        "{\"ref\":\"develop\",\"inputs\":{\"delay_minutes\":\"0\",\"reason\":\"published from the CRM\"}}",
                        true))
                .andRespond(withNoContent());

        actions("example-owner/example-repo").dispatch(GitHubSiteBuilds.PUBLISH_NOW_REASON, 0);

        server.verify();
    }
}
