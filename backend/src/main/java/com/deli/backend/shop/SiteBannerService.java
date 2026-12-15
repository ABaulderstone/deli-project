package com.deli.backend.shop;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.product.CategoryRepository;
import com.deli.backend.product.ProductRepository;
import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;
import com.deli.backend.shop.dtos.BannerLinkResponse;
import com.deli.backend.shop.dtos.BannerResponse;
import com.deli.backend.shop.dtos.UpdateBannerRequest;
import com.deli.backend.shop.entities.BannerLinkType;
import com.deli.backend.shop.entities.SiteBanner;
import com.deli.backend.storefront.dtos.PublicBanner;
import com.deli.backend.storefront.dtos.PublicBannerLink;
import com.deli.backend.siterebuild.SiteChanges;

/**
 * The storefront's single banner: staff read and replace it; the public catalog gets it while it's
 * on and hasn't ended, linking by slug.
 */
@Service
public class SiteBannerService {

    private final SiteBannerRepository repo;
    private final ProductRepository productRepo;
    private final CategoryRepository categoryRepo;
    private final Clock clock;
    private final SiteChanges siteChanges;

    public SiteBannerService(SiteBannerRepository repo, ProductRepository productRepo,
            CategoryRepository categoryRepo, Clock clock, SiteChanges siteChanges) {
        this.repo = repo;
        this.productRepo = productRepo;
        this.categoryRepo = categoryRepo;
        this.clock = clock;
        this.siteChanges = siteChanges;
    }

    @Transactional(readOnly = true)
    public BannerResponse get() {
        return toResponse(current());
    }

    @Transactional
    public BannerResponse replace(UpdateBannerRequest data) {
        BannerLinkType linkType = data.link() == null ? null : BannerLinkType.valueOf(data.link().type());
        UUID targetId = data.link() == null ? null : data.link().id();
        if (linkType == BannerLinkType.PRODUCT && !productRepo.existsById(targetId)) {
            throw new ValidationException(Map.of("link.id", List.of("doesn't match a product")));
        }
        if (linkType == BannerLinkType.CATEGORY && !categoryRepo.existsById(targetId)) {
            throw new ValidationException(Map.of("link.id", List.of("doesn't match a category")));
        }

        SiteBanner banner = current();
        banner.setEnabled(data.enabled());
        banner.setText(data.text());
        banner.setLink(linkType, targetId);
        banner.setWindow(data.startsAt(), data.endsAt());
        SiteBanner saved = repo.saveAndFlush(banner);
        siteChanges.changed(SiteChanges.BANNER);
        return toResponse(saved);
    }

    /**
     * The banner for {@code GET /public/catalog}: empty while it's off or once it has ended. One
     * that starts later is included (with its dates), so the storefront's script can show it on time
     * without a rebuild. A link to something not published (inactive, or deleted) is left out.
     */
    @Transactional(readOnly = true)
    public Optional<PublicBanner> published() {
        SiteBanner banner = current();
        if (!banner.isEnabled() || banner.getText() == null
                || (banner.getEndsAt() != null && !banner.getEndsAt().isAfter(clock.instant()))) {
            return Optional.empty();
        }
        return Optional.of(new PublicBanner(banner.getText(), publicLink(banner), banner.getStartsAt(),
                banner.getEndsAt()));
    }

    private SiteBanner current() {
        return repo.findById(SiteBanner.ID).orElseGet(SiteBanner::new);
    }

    private PublicBannerLink publicLink(SiteBanner banner) {
        if (banner.getLinkType() == null) {
            return null;
        }
        return switch (banner.getLinkType()) {
            case HOURS -> new PublicBannerLink(BannerLinkType.HOURS.name(), null);
            case PRODUCT -> optional(banner.getLinkProductId()).flatMap(productRepo::findById)
                    .filter(p -> p.isActive() && p.getCategory().isActive())
                    .map(p -> new PublicBannerLink(BannerLinkType.PRODUCT.name(), p.getSlug())).orElse(null);
            case CATEGORY -> optional(banner.getLinkCategoryId()).flatMap(categoryRepo::findById)
                    .filter(Category::isActive)
                    .map(c -> new PublicBannerLink(BannerLinkType.CATEGORY.name(), c.getSlug())).orElse(null);
        };
    }

    private BannerResponse toResponse(SiteBanner banner) {
        return new BannerResponse(banner.isEnabled(), banner.getText(), staffLink(banner), banner.getStartsAt(),
                banner.getEndsAt());
    }

    /** A product or category link whose target was deleted (id nulled by the database) reads as no link. */
    private BannerLinkResponse staffLink(SiteBanner banner) {
        if (banner.getLinkType() == null) {
            return null;
        }
        return switch (banner.getLinkType()) {
            case HOURS -> new BannerLinkResponse(BannerLinkType.HOURS.name(), null, null);
            case PRODUCT -> optional(banner.getLinkProductId()).flatMap(productRepo::findById)
                    .map(Product::getName)
                    .map(name -> new BannerLinkResponse(BannerLinkType.PRODUCT.name(), banner.getLinkProductId(), name))
                    .orElse(null);
            case CATEGORY -> optional(banner.getLinkCategoryId()).flatMap(categoryRepo::findById)
                    .map(Category::getName)
                    .map(name -> new BannerLinkResponse(BannerLinkType.CATEGORY.name(), banner.getLinkCategoryId(),
                            name))
                    .orElse(null);
        };
    }

    private static Optional<UUID> optional(UUID id) {
        return Optional.ofNullable(id);
    }
}
