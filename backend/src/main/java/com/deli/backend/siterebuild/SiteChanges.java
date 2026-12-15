package com.deli.backend.siterebuild;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * What catalogue writes call to say the storefront is out of date. Call it inside the write's
 * transaction: {@link SiteRebuildListener} only acts after a commit, so a rolled-back write starts
 * nothing. With the rebuild off (dev, test, until set up) nothing listens.
 */
@Component
public class SiteChanges {

    public static final String CATEGORY = "category";
    public static final String PRODUCT = "product";
    public static final String VARIANT = "variant";
    public static final String IMAGE = "image";
    public static final String OPENING_HOURS = "opening hours";
    public static final String BANNER = "banner";

    private final ApplicationEventPublisher publisher;

    public SiteChanges(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    public void changed(String what) {
        publisher.publishEvent(new SiteChangedEvent(what));
    }
}
