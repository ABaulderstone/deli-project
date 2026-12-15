package com.deli.backend.siterebuild;

/**
 * Something the public catalog shows has changed, so the storefront needs rebuilding.
 *
 * @param what a generic label for the run's name ("product", "opening hours"). The repo and its
 *             Actions history are public, so never a name: an inactive product's would leak.
 */
public record SiteChangedEvent(String what) {
}
