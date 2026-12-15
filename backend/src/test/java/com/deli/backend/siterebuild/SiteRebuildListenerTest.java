package com.deli.backend.siterebuild;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SiteRebuildListenerTest {

    private static final Instant T0 = Instant.parse("2026-12-15T09:00:00Z");

    @Mock
    private GitHubWorkflowDispatcher dispatcher;
    @Mock
    private Clock clock;

    private SiteRebuildListener listener;

    @BeforeEach
    void setUp() {
        listener = new SiteRebuildListener(dispatcher, clock, Duration.ofSeconds(60));
    }

    @Test
    void onSiteChanged_firstChange_dispatchesWithWhatChanged() {
        when(clock.instant()).thenReturn(T0);

        listener.onSiteChanged(new SiteChangedEvent(SiteChanges.OPENING_HOURS));

        verify(dispatcher).dispatch(SiteChanges.OPENING_HOURS);
    }

    @Test
    void onSiteChanged_withinTheThrottle_sendsNothingMore() {
        when(clock.instant()).thenReturn(T0, T0.plusSeconds(59));

        listener.onSiteChanged(new SiteChangedEvent(SiteChanges.PRODUCT));
        listener.onSiteChanged(new SiteChangedEvent(SiteChanges.BANNER));

        verify(dispatcher).dispatch(SiteChanges.PRODUCT);
        verify(dispatcher, times(1)).dispatch(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void onSiteChanged_afterTheThrottle_dispatchesAgain() {
        when(clock.instant()).thenReturn(T0, T0.plusSeconds(60));

        listener.onSiteChanged(new SiteChangedEvent(SiteChanges.PRODUCT));
        listener.onSiteChanged(new SiteChangedEvent(SiteChanges.BANNER));

        verify(dispatcher).dispatch(SiteChanges.PRODUCT);
        verify(dispatcher).dispatch(SiteChanges.BANNER);
    }

    @Test
    void onSiteChanged_dispatchFails_isSwallowedAndTheNextChangeTriesAgain() {
        when(clock.instant()).thenReturn(T0, T0.plusSeconds(5));
        doThrow(new IllegalStateException("GitHub is down")).when(dispatcher).dispatch(SiteChanges.PRODUCT);

        assertThatCode(() -> listener.onSiteChanged(new SiteChangedEvent(SiteChanges.PRODUCT)))
                .doesNotThrowAnyException();
        listener.onSiteChanged(new SiteChangedEvent(SiteChanges.VARIANT));

        verify(dispatcher).dispatch(SiteChanges.VARIANT);
    }
}
