package com.deli.backend.siterebuild;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.deli.backend.common.exceptions.ServiceUnavailableException;
import com.deli.backend.siterebuild.GitHubActions.WorkflowJob;
import com.deli.backend.siterebuild.GitHubActions.WorkflowRun;
import com.deli.backend.siterebuild.dtos.SiteBuildResponse;
import com.deli.backend.siterebuild.dtos.SiteBuildResponse.SiteBuildState;

@ExtendWith(MockitoExtension.class)
class GitHubSiteBuildsTest {

    private static final Instant T0 = Instant.parse("2026-12-15T09:00:00Z");

    @Mock
    private GitHubActions actions;
    @Mock
    private SiteRebuildListener listener;
    @Mock
    private Clock clock;

    private GitHubSiteBuilds builds;

    @BeforeEach
    void setUp() {
        builds = new GitHubSiteBuilds(actions, listener, clock);
    }

    private static final WorkflowRun DEPLOYED = new WorkflowRun(1, "push", "completed", "success", T0);
    private static final List<WorkflowJob> DEPLOY_JOBS = List.of(
            new WorkflowJob("Deploy to staging", "completed", "success", T0, T0.plusSeconds(120)));

    @Test
    void status_withinTenSeconds_isServedFromTheCache() {
        when(clock.instant()).thenReturn(T0, T0.plusSeconds(9));
        when(actions.delayMinutes()).thenReturn(5);
        when(actions.recentRuns()).thenReturn(List.of(DEPLOYED));
        when(actions.jobs(1)).thenReturn(DEPLOY_JOBS);

        SiteBuildResponse first = builds.status();
        SiteBuildResponse second = builds.status();

        assertThat(second).isSameAs(first);
        verify(actions, times(1)).recentRuns();
    }

    @Test
    void status_completedRunsJobsAreLookedUpOnce() {
        when(clock.instant()).thenReturn(T0, T0.plusSeconds(11));
        when(actions.delayMinutes()).thenReturn(5);
        when(actions.recentRuns()).thenReturn(List.of(DEPLOYED));
        when(actions.jobs(1)).thenReturn(DEPLOY_JOBS);

        builds.status();
        SiteBuildResponse later = builds.status();

        assertThat(later.lastPublishedAt()).isEqualTo(T0.plusSeconds(120));
        verify(actions, times(2)).recentRuns();
        verify(actions, times(1)).jobs(1);
    }

    @Test
    void status_gitHubFails_isUnknownKeepingTheLastKnownTimes() {
        when(clock.instant()).thenReturn(T0, T0.plusSeconds(11));
        when(actions.delayMinutes()).thenReturn(5);
        when(actions.recentRuns()).thenReturn(List.of(DEPLOYED)).thenThrow(new IllegalStateException("timeout"));
        when(actions.jobs(1)).thenReturn(DEPLOY_JOBS);

        builds.status();
        SiteBuildResponse status = builds.status();

        assertThat(status.state()).isEqualTo(SiteBuildState.UNKNOWN);
        assertThat(status.lastPublishedAt()).isEqualTo(T0.plusSeconds(120));
        assertThat(status.lastRequestedAt()).isEqualTo(T0);
    }

    @Test
    void status_gitHubFailsFirstTime_isUnknownWithNothingKnown() {
        when(clock.instant()).thenReturn(T0);
        when(actions.recentRuns()).thenThrow(new IllegalStateException("timeout"));

        assertThat(builds.status())
                .isEqualTo(new SiteBuildResponse(true, SiteBuildState.UNKNOWN, null, null, null));
    }

    @Test
    void publishNow_dispatchesWithNoDelayResetsTheThrottleAndDropsTheCache() {
        when(clock.instant()).thenReturn(T0, T0.plusSeconds(1), T0.plusSeconds(2));
        when(actions.delayMinutes()).thenReturn(5);
        when(actions.recentRuns()).thenReturn(List.of(DEPLOYED));
        when(actions.jobs(1)).thenReturn(DEPLOY_JOBS);
        builds.status();

        Instant requestedAt = builds.publishNow();
        builds.status();

        assertThat(requestedAt).isEqualTo(T0.plusSeconds(1));
        verify(actions).dispatch(GitHubSiteBuilds.PUBLISH_NOW_REASON, 0);
        verify(listener).resetThrottle();
        verify(actions, times(2)).recentRuns();
    }

    @Test
    void publishNow_gitHubRefuses_throws503AndKeepsTheThrottle() {
        doThrow(new IllegalStateException("422")).when(actions).dispatch(GitHubSiteBuilds.PUBLISH_NOW_REASON, 0);

        assertThatThrownBy(() -> builds.publishNow())
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("on their own");
        verify(listener, never()).resetThrottle();
    }
}
