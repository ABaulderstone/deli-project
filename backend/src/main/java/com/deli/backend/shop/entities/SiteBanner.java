package com.deli.backend.shop.entities;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The storefront's single banner (V16). The link target is kept as plain ids rather than
 * associations: the database nulls them if the product or category is deleted, and readers look the
 * target up when they need its name or slug.
 */
@Entity
@Table(name = "site_banner")
public class SiteBanner {

    /** The only row's id. */
    public static final short ID = 1;

    @Id
    @Column(nullable = false, updatable = false)
    private short id = ID;

    @Column(nullable = false)
    private boolean enabled;

    @Column(length = 120)
    private String text;

    @Enumerated(EnumType.STRING)
    @Column(name = "link_type", length = 10)
    private BannerLinkType linkType;

    @Column(name = "link_product_id")
    private UUID linkProductId;

    @Column(name = "link_category_id")
    private UUID linkCategoryId;

    @Column(name = "starts_at")
    private Instant startsAt;

    @Column(name = "ends_at")
    private Instant endsAt;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public BannerLinkType getLinkType() {
        return linkType;
    }

    public UUID getLinkProductId() {
        return linkProductId;
    }

    public UUID getLinkCategoryId() {
        return linkCategoryId;
    }

    /** Sets the link; {@code targetId} is the product or category id (ignored for HOURS and no link). */
    public void setLink(BannerLinkType type, UUID targetId) {
        this.linkType = type;
        this.linkProductId = type == BannerLinkType.PRODUCT ? targetId : null;
        this.linkCategoryId = type == BannerLinkType.CATEGORY ? targetId : null;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public void setWindow(Instant startsAt, Instant endsAt) {
        this.startsAt = startsAt;
        this.endsAt = endsAt;
    }

    /** The product or category the link points at, or {@code null} (HOURS, no link, or a deleted target). */
    public UUID getLinkTargetId() {
        return linkProductId != null ? linkProductId : linkCategoryId;
    }
}
