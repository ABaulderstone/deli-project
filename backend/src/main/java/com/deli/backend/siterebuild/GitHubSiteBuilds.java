package com.deli.backend.siterebuild;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.deli.backend.common.exceptions.ServiceUnavailableException;
import com.deli.backend.siterebuild.GitHubActions.WorkflowJob;
import com.deli.backend.siterebuild.GitHubActions.WorkflowRun;
import com.deli.backend.siterebuild.dtos.SiteBuildResponse;

/**
 * Build status and "Publish changes now", read from and sent to GitHub Actions.
 *
 * <p>The status is cached for {@link #STATUS_TTL}, so several open tabs polling make few GitHub
 * calls, and a completed run's jobs are remembered (they never change). If GitHub can't be asked,
 * the status is {@code UNKNOWN} with the last known timestamps, rather than an error.
 */
class GitHubSiteBuilds implements SiteBuilds {

    static final Duration STATUS_TTL = Duration.ofSeconds(10);
    static final String PUBLISH_NOW_REASON = "published from the CRM";
    private static final int COMPLETED_JOBS_KEPT = 50;
    private static final Logger log = LoggerFactory.getLogger(GitHubSiteBuilds.class);

    private final GitHubActions actions;
    private final SiteRebuildListener listener;
    private final Clock clock;

    private SiteBuildResponse cached;
    private Instant cachedAt;
    private final Map<Long, List<WorkflowJob>> completedJobs = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, List<WorkflowJob>> eldest) {
            return size() > COMPLETED_JOBS_KEPT;
        }
    };

    GitHubSiteBuilds(GitHubActions actions, SiteRebuildListener listener, Clock clock) {
        this.actions = actions;
        this.listener = listener;
        this.clock = clock;
    }

    @Override
    public synchronized SiteBuildResponse status() {
        Instant now = clock.instant();
        if (cached != null && now.isBefore(cachedAt.plus(STATUS_TTL))) {
            return cached;
        }
        try {
            List<WorkflowRun> runs = actions.recentRuns();
            Map<Long, Boolean> completed = new LinkedHashMap<>();
            runs.forEach(run -> completed.put(run.id(), run.completed()));
            cached = SiteBuildStatus.from(runs, id -> jobsOf(id, completed.getOrDefault(id, false)),
                    Duration.ofMinutes(actions.delayMinutes()));
        } catch (RuntimeException ex) {
            log.warn("Couldn't read the storefront's build status from GitHub: {}", ex.getMessage());
            cached = cached == null
                    ? new SiteBuildResponse(true, SiteBuildResponse.SiteBuildState.UNKNOWN, null, null, null)
                    : cached.unknown();
        }
        cachedAt = now;
        return cached;
    }

    @Override
    public synchronized Instant publishNow() {
        try {
            actions.dispatch(PUBLISH_NOW_REASON, 0);
        } catch (RuntimeException ex) {
            log.warn("Couldn't start a storefront build: {}", ex.getMessage());
            throw new ServiceUnavailableException("GitHub didn't accept the request, so nothing was published. "
                    + "Try again in a minute: changes still go live on their own within about 10 minutes.");
        }
        // the next change gets its own (debounced) build instead of counting as covered by this one
        listener.resetThrottle();
        cached = null;
        return clock.instant();
    }

    private List<WorkflowJob> jobsOf(long runId, boolean completed) {
        if (!completed) {
            return actions.jobs(runId);
        }
        return completedJobs.computeIfAbsent(runId, actions::jobs);
    }
}
