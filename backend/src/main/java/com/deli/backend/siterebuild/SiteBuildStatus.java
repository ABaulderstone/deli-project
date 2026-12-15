package com.deli.backend.siterebuild;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.LongFunction;

import com.deli.backend.siterebuild.GitHubActions.WorkflowJob;
import com.deli.backend.siterebuild.GitHubActions.WorkflowRun;
import com.deli.backend.siterebuild.dtos.SiteBuildResponse;
import com.deli.backend.siterebuild.dtos.SiteBuildResponse.SiteBuildState;

/**
 * Works out the website's status from the storefront workflow's recent runs.
 *
 * <ul>
 * <li>Runs started by the nightly schedule are ignored: on the default branch they only start the
 * real nightly runs (as {@code workflow_dispatch}) and never deploy.</li>
 * <li><b>Last published</b>: the newest successful "Deploy to …" job's end. A run's own success
 * isn't enough: a run whose wait was cancelled by a newer change skips its deploy.</li>
 * <li><b>Last requested</b>: when the newest run was created.</li>
 * <li><b>State</b>, over the unfinished runs: one deploying (or queued to) makes it {@code BUILDING};
 * otherwise one in its wait job makes it {@code WAITING}, publishing about {@code delay} after the
 * newest wait started. A run that hasn't started any job yet counts as {@code BUILDING}.</li>
 * </ul>
 */
final class SiteBuildStatus {

    // keep in step with the job names in .github/workflows/deploy-storefront.yml
    static final String WAIT_JOB = "Wait for more changes";
    static final String DEPLOY_JOB_PREFIX = "Deploy to ";

    /** Completed runs looked at for the last publish; older ones are almost never needed. */
    static final int PUBLISHED_LOOKBACK = 5;

    private SiteBuildStatus() {
    }

    static SiteBuildResponse from(List<WorkflowRun> runs, LongFunction<List<WorkflowJob>> jobsOf, Duration delay) {
        List<WorkflowRun> relevant = runs.stream().filter(run -> !"schedule".equals(run.event())).toList();

        Instant lastRequestedAt = relevant.isEmpty() ? null : relevant.getFirst().createdAt();
        Instant lastPublishedAt = relevant.stream()
                .filter(run -> run.completed() && "success".equals(run.conclusion()))
                .limit(PUBLISHED_LOOKBACK)
                .map(run -> deployJob(jobsOf.apply(run.id()))
                        .filter(job -> "success".equals(job.conclusion()))
                        .map(WorkflowJob::completedAt)
                        .orElse(null))
                .filter(at -> at != null)
                .findFirst()
                .orElse(null);

        boolean building = false;
        Instant waitingSince = null;
        for (WorkflowRun run : relevant.stream().filter(run -> !run.completed()).toList()) {
            List<WorkflowJob> jobs = jobsOf.apply(run.id());
            Optional<WorkflowJob> deploy = deployJob(jobs).filter(job -> !"completed".equals(job.status()));
            Optional<WorkflowJob> wait = jobs.stream()
                    .filter(job -> WAIT_JOB.equals(job.name()) && "in_progress".equals(job.status()))
                    .findFirst();
            // the wait first: GitHub may already list the deploy job (queued) while the wait runs
            if (wait.isPresent()) {
                Instant started = wait.get().startedAt() != null ? wait.get().startedAt() : run.createdAt();
                waitingSince = waitingSince == null || started.isAfter(waitingSince) ? started : waitingSince;
            } else if (deploy.isPresent()) {
                building = true;
            } else if (jobs.stream().noneMatch(job -> "completed".equals(job.status()) || "in_progress".equals(job.status()))) {
                building = true; // just created: its jobs haven't started yet
            }
        }

        SiteBuildState state = building ? SiteBuildState.BUILDING
                : waitingSince != null ? SiteBuildState.WAITING
                : SiteBuildState.IDLE;
        Instant publishesAt = waitingSince == null ? null : waitingSince.plus(delay);
        return new SiteBuildResponse(true, state, lastPublishedAt, lastRequestedAt, publishesAt);
    }

    private static Optional<WorkflowJob> deployJob(List<WorkflowJob> jobs) {
        return jobs.stream().filter(job -> job.name() != null && job.name().startsWith(DEPLOY_JOB_PREFIX)).findFirst();
    }
}
