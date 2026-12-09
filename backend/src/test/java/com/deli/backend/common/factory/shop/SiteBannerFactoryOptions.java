package com.deli.backend.common.factory.shop;

import java.time.Instant;
import java.util.UUID;

import com.deli.backend.shop.entities.BannerLinkType;

/** The banner; by default on, with generated text, no link and no dates. */
public class SiteBannerFactoryOptions {

    private final Boolean enabled;
    private final String text;
    private final BannerLinkType linkType;
    private final UUID linkTargetId;
    private final Instant startsAt;
    private final Instant endsAt;

    private SiteBannerFactoryOptions(Builder builder) {
        this.enabled = builder.enabled;
        this.text = builder.text;
        this.linkType = builder.linkType;
        this.linkTargetId = builder.linkTargetId;
        this.startsAt = builder.startsAt;
        this.endsAt = builder.endsAt;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public String getText() {
        return text;
    }

    public BannerLinkType getLinkType() {
        return linkType;
    }

    public UUID getLinkTargetId() {
        return linkTargetId;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private Boolean enabled;
        private String text;
        private BannerLinkType linkType;
        private UUID linkTargetId;
        private Instant startsAt;
        private Instant endsAt;

        public Builder enabled(Boolean enabled) {
            this.enabled = enabled;
            return this;
        }

        public Builder text(String text) {
            this.text = text;
            return this;
        }

        /** {@code targetId} is the product or category id ({@code null} for HOURS). */
        public Builder link(BannerLinkType type, UUID targetId) {
            this.linkType = type;
            this.linkTargetId = targetId;
            return this;
        }

        public Builder window(Instant startsAt, Instant endsAt) {
            this.startsAt = startsAt;
            this.endsAt = endsAt;
            return this;
        }

        public SiteBannerFactoryOptions build() {
            return new SiteBannerFactoryOptions(this);
        }
    }
}
