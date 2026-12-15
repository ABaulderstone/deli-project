package com.deli.backend.siterebuild;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Starts a storefront rebuild after each committed catalogue change. It runs on its own thread
 * ({@code siteRebuildExecutor}), so staff never wait on GitHub, and a failure is only logged: the
 * nightly build is the backstop.
 *
 * <p>The debounce lives in the workflow (each dispatch restarts its wait), so nothing here needs to
 * survive the container scaling to zero. A change within {@code throttle} of the last dispatch
 * sends nothing: that dispatch's build starts {@code delayMinutes} after it, so it includes the
 * change anyway, and a burst of edits makes one call.
 */
public class SiteRebuildListener {

    private static final Logger log = LoggerFactory.getLogger(SiteRebuildListener.class);

    private final GitHubActions actions;
    private final Clock clock;
    private final Duration throttle;

    private Instant lastDispatch;

    SiteRebuildListener(GitHubActions actions, Clock clock, Duration throttle) {
        this.actions = actions;
        this.clock = clock;
        this.throttle = throttle;
    }

    @Async(SiteRebuildConfiguration.EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public synchronized void onSiteChanged(SiteChangedEvent event) {
        Instant now = clock.instant();
        if (lastDispatch != null && now.isBefore(lastDispatch.plus(throttle))) {
            log.debug("Storefront rebuild already requested at {}; {} change included", lastDispatch, event.what());
            return;
        }
        try {
            actions.dispatch(event.what() + " changed");
            lastDispatch = now;
            log.info("Requested a storefront rebuild ({} changed)", event.what());
        } catch (RuntimeException ex) {
            // not remembered as sent, so the next change tries again
            log.warn("Couldn't request a storefront rebuild ({} changed); the nightly build will publish it: {}",
                    event.what(), ex.getMessage());
        }
    }

    /**
     * Called after "Publish changes now": that build starts straight away, so a change made after it
     * must request its own build rather than count as covered by the last dispatch.
     */
    public synchronized void resetThrottle() {
        lastDispatch = null;
    }
}
