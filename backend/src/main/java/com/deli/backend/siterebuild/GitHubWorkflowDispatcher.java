package com.deli.backend.siterebuild;

import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

/**
 * Starts the storefront workflow on the stage's branch ({@code workflow_dispatch}). GitHub answers
 * 204 with no body. The workflow waits {@code delay_minutes} before building, and a newer
 * dispatch cancels a run that's still waiting (see {@code deploy-storefront.yml}).
 */
public class GitHubWorkflowDispatcher {

    private final RestClient http;
    private final GitHubAppTokens tokens;
    private final String owner;
    private final String name;
    private final String workflow;
    private final String ref;
    private final int delayMinutes;

    GitHubWorkflowDispatcher(RestClient http, GitHubAppTokens tokens, String repository, String workflow, String ref,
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

    /** @param what the change, shown in the run's name ("Rebuild: opening hours") */
    void dispatch(String what) {
        http.post()
                .uri("/repos/{owner}/{name}/actions/workflows/{workflow}/dispatches", owner, name, workflow)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.token())
                .body(Map.of("ref", ref, "inputs", Map.of(
                        "delay_minutes", String.valueOf(delayMinutes),
                        "reason", what)))
                .retrieve()
                .toBodilessEntity();
    }
}
