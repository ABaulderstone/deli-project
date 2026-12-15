package com.deli.backend.siterebuild;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.deli.backend.siterebuild.GitHubActions.WorkflowJob;
import com.deli.backend.siterebuild.GitHubActions.WorkflowRun;
import com.deli.backend.siterebuild.dtos.SiteBuildResponse;
import com.deli.backend.siterebuild.dtos.SiteBuildResponse.SiteBuildState;

class SiteBuildStatusTest {

    private static final Instant T0 = Instant.parse("2026-12-15T09:00:00Z");
    private static final Duration DELAY = Duration.ofMinutes(5);

    private final Map<Long, List<WorkflowJob>> jobs = new HashMap<>();

    private static Instant at(int minutes) {
        return T0.plus(Duration.ofMinutes(minutes));
    }

    private static WorkflowRun completed(long id, String event, String conclusion, int createdAt) {
        return new WorkflowRun(id, event, "completed", conclusion, at(createdAt));
    }

    private static WorkflowRun running(long id, int createdAt) {
        return new WorkflowRun(id, "workflow_dispatch", "in_progress", null, at(createdAt));
    }

    private static WorkflowJob job(String name, String status, String conclusion, Integer startedAt, Integer completedAt) {
        return new WorkflowJob(name, status, conclusion, startedAt == null ? null : at(startedAt),
                completedAt == null ? null : at(completedAt));
    }

    private static WorkflowJob deployed(int startedAt, int completedAt) {
        return job("Deploy to staging", "completed", "success", startedAt, completedAt);
    }

    private SiteBuildResponse status(WorkflowRun... runs) {
        return SiteBuildStatus.from(List.of(runs), id -> jobs.getOrDefault(id, List.of()), DELAY);
    }

    @Test
    void from_noRuns_isIdleWithNothingKnown() {
        SiteBuildResponse status = status();

        assertThat(status).isEqualTo(new SiteBuildResponse(true, SiteBuildState.IDLE, null, null, null));
    }

    @Test
    void from_lastRunDeployed_isIdleWithTheDeployJobsEnd() {
        jobs.put(1L, List.of(job(SiteBuildStatus.WAIT_JOB, "completed", "success", 0, 5), deployed(5, 8)));

        SiteBuildResponse status = status(completed(1, "workflow_dispatch", "success", 0));

        assertThat(status.state()).isEqualTo(SiteBuildState.IDLE);
        assertThat(status.lastPublishedAt()).isEqualTo(at(8));
        assertThat(status.lastRequestedAt()).isEqualTo(at(0));
    }

    @Test
    void from_waitingRun_isWaitingAndPublishesAboutTheDelayAfterItsWaitStarted() {
        jobs.put(2L, List.of(job(SiteBuildStatus.WAIT_JOB, "in_progress", null, 21, null),
                job("Deploy to staging", "queued", null, null, null)));
        jobs.put(1L, List.of(deployed(5, 8)));

        SiteBuildResponse status = status(running(2, 20), completed(1, "push", "success", 0));

        assertThat(status.state()).isEqualTo(SiteBuildState.WAITING);
        assertThat(status.publishesAt()).isEqualTo(at(26));
        assertThat(status.lastRequestedAt()).isEqualTo(at(20));
        assertThat(status.lastPublishedAt()).isEqualTo(at(8));
    }

    @Test
    void from_deployRunning_isBuilding() {
        jobs.put(2L, List.of(job(SiteBuildStatus.WAIT_JOB, "completed", "success", 20, 25),
                job("Deploy to staging", "in_progress", null, 25, null)));

        SiteBuildResponse status = status(running(2, 20));

        assertThat(status.state()).isEqualTo(SiteBuildState.BUILDING);
        assertThat(status.publishesAt()).isNull();
    }

    @Test
    void from_oneBuildingAndANewerOneWaiting_isBuildingAndSaysWhenTheNextPublishes() {
        jobs.put(3L, List.of(job(SiteBuildStatus.WAIT_JOB, "in_progress", null, 30, null)));
        jobs.put(2L, List.of(job("Deploy to staging", "in_progress", null, 25, null)));

        SiteBuildResponse status = status(running(3, 30), running(2, 20));

        assertThat(status.state()).isEqualTo(SiteBuildState.BUILDING);
        assertThat(status.publishesAt()).isEqualTo(at(35));
    }

    @Test
    void from_runJustCreated_isBuilding() {
        jobs.put(4L, List.of());

        assertThat(status(running(4, 40)).state()).isEqualTo(SiteBuildState.BUILDING);
    }

    @Test
    void from_runWhoseWaitWasCancelled_isNotAPublish() {
        jobs.put(2L, List.of(job(SiteBuildStatus.WAIT_JOB, "completed", "cancelled", 20, 22),
                job("Deploy to staging", "completed", "skipped", null, null)));
        jobs.put(1L, List.of(deployed(5, 8)));

        SiteBuildResponse status = status(completed(2, "workflow_dispatch", "cancelled", 20),
                completed(1, "push", "success", 0));

        assertThat(status.state()).isEqualTo(SiteBuildState.IDLE);
        assertThat(status.lastPublishedAt()).isEqualTo(at(8));
        assertThat(status.lastRequestedAt()).isEqualTo(at(20));
    }

    @Test
    void from_successfulRunThatSkippedItsDeploy_isNotAPublish() {
        jobs.put(2L, List.of(job("Deploy to staging", "completed", "skipped", null, null)));
        jobs.put(1L, List.of(deployed(5, 8)));

        SiteBuildResponse status = status(completed(2, "workflow_dispatch", "success", 20),
                completed(1, "push", "success", 0));

        assertThat(status.lastPublishedAt()).isEqualTo(at(8));
    }

    @Test
    void from_nightlyStarterRuns_areIgnored() {
        jobs.put(1L, List.of(deployed(5, 8)));

        SiteBuildResponse status = status(completed(9, "schedule", "success", 60), completed(1, "push", "success", 0));

        assertThat(status.lastRequestedAt()).isEqualTo(at(0));
        assertThat(status.lastPublishedAt()).isEqualTo(at(8));
    }
}
