package com.deli.backend.siterebuild;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.JsonNode;

/**
 * The storefront workflow on GitHub Actions, on this stage's branch: start it
 * ({@code workflow_dispatch}, 204 with no body) and read its recent runs and their jobs. The
 * workflow waits {@code delay_minutes} before building, and a newer dispatch cancels a run that's
 * still waiting (see {@code deploy-storefront.yml}).
 */
public class GitHubActions {

    private final RestClient http;
    private final GitHubAppTokens tokens;
    private final String owner;
    private final String name;
    private final String workflow;
    private final String ref;
    private final int delayMinutes;

    GitHubActions(RestClient http, GitHubAppTokens tokens, String repository, String workflow, String ref,
            int delayMinutes) {
        String[] parts = repository.split("/");
        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            throw new IllegalStateException("app.site-rebuild.repository must be owner/name, was '" + repository + "'");
        }
        this.http = http;
        this.tokens = tokens;
        this.owner = parts[0];
        this.name = parts[1];
        this.workflow = workflow;
        this.ref = ref;
        this.delayMinutes = delayMinutes;
    }

    int delayMinutes() {
        return delayMinutes;
    }

    /** Starts a debounced build (the configured delay). */
    void dispatch(String reason) {
        dispatch(reason, delayMinutes);
    }

    /**
     * @param reason shown in the run's name ("Rebuild: opening hours changed"): generic words only,
     *               since the repo's Actions history is public
     * @param delay  minutes the run waits before building; 0 builds straight away and cancels a run
     *               that's still waiting
     */
    void dispatch(String reason, int delay) {
        http.post()
                .uri("/repos/{owner}/{name}/actions/workflows/{workflow}/dispatches", owner, name, workflow)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.token())
                .body(Map.of("ref", ref, "inputs", Map.of(
                        "delay_minutes", String.valueOf(delay),
                        "reason", reason)))
                .retrieve()
                .toBodilessEntity();
    }

    /** The workflow's latest runs on this branch, newest first (any event, including the nightly starter). */
    List<WorkflowRun> recentRuns() {
        JsonNode body = http.get()
                .uri("/repos/{owner}/{name}/actions/workflows/{workflow}/runs?branch={ref}&per_page=20",
                        owner, name, workflow, ref)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.token())
                .retrieve()
                .body(JsonNode.class);
        List<WorkflowRun> runs = new ArrayList<>();
        for (JsonNode run : array(body, "workflow_runs")) {
            runs.add(new WorkflowRun(run.path("id").asLong(), text(run, "event"), text(run, "status"),
                    text(run, "conclusion"), instant(run, "created_at")));
        }
        return runs;
    }

    List<WorkflowJob> jobs(long runId) {
        JsonNode body = http.get()
                .uri("/repos/{owner}/{name}/actions/runs/{id}/jobs", owner, name, runId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.token())
                .retrieve()
                .body(JsonNode.class);
        List<WorkflowJob> jobs = new ArrayList<>();
        for (JsonNode job : array(body, "jobs")) {
            jobs.add(new WorkflowJob(text(job, "name"), text(job, "status"), text(job, "conclusion"),
                    instant(job, "started_at"), instant(job, "completed_at")));
        }
        return jobs;
    }

    private static Iterable<JsonNode> array(JsonNode body, String field) {
        if (body == null || !body.path(field).isArray()) {
            throw new IllegalStateException("GitHub's response had no " + field + " list");
        }
        return body.path(field);
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isString() ? value.asString() : null;
    }

    private static Instant instant(JsonNode node, String field) {
        String value = text(node, field);
        return value == null ? null : Instant.parse(value);
    }

    /** One run of the workflow. {@code conclusion} is null until it has finished. */
    record WorkflowRun(long id, String event, String status, String conclusion, Instant createdAt) {

        boolean completed() {
            return "completed".equals(status);
        }
    }

    /** One job of a run, e.g. "Wait for more changes" or "Deploy to staging". */
    record WorkflowJob(String name, String status, String conclusion, Instant startedAt, Instant completedAt) {
    }
}
