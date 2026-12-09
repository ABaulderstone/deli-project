package com.deli.backend.common.factory.shop;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.common.factory.BaseFactory;
import com.deli.backend.shop.SiteBannerRepository;
import com.deli.backend.shop.entities.SiteBanner;
import com.github.javafaker.Faker;

@Component
@Profile("test")
public class SiteBannerFactory extends BaseFactory {

    private final SiteBannerRepository repo;

    public SiteBannerFactory(Faker faker, SiteBannerRepository repo) {
        super(faker);
        this.repo = repo;
    }

    /** Builds the unsaved banner (there's only ever one row). */
    public SiteBanner build(SiteBannerFactoryOptions options) {
        SiteBanner banner = new SiteBanner();
        banner.setEnabled(options.getEnabled() != null ? options.getEnabled() : true);
        banner.setText(options.getText() != null ? options.getText() : "Special " + incrementAndGet());
        banner.setLink(options.getLinkType(), options.getLinkTargetId());
        banner.setWindow(options.getStartsAt(), options.getEndsAt());
        return banner;
    }

    public SiteBanner build() {
        return build(SiteBannerFactoryOptions.builder().build());
    }

    public SiteBanner create(SiteBannerFactoryOptions options) {
        return repo.saveAndFlush(build(options));
    }

    public SiteBanner create() {
        return create(SiteBannerFactoryOptions.builder().build());
    }

    /** The saved banner (fails if there isn't one). */
    public SiteBanner find() {
        return repo.findById(SiteBanner.ID).orElseThrow();
    }

    @Override
    public boolean repoEmpty() {
        return repo.count() == 0;
    }
}
