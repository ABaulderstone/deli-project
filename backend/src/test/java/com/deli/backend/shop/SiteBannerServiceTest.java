package com.deli.backend.shop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.product.CategoryRepository;
import com.deli.backend.product.ProductRepository;
import com.deli.backend.shop.dtos.BannerLinkRequest;
import com.deli.backend.shop.dtos.UpdateBannerRequest;
import com.deli.backend.shop.entities.SiteBanner;
import com.deli.backend.siterebuild.SiteChanges;

@ExtendWith(MockitoExtension.class)
class SiteBannerServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-20T00:00:00Z");

    @Mock
    private SiteChanges siteChanges;
    @Mock
    private SiteBannerRepository repo;
    @Mock
    private ProductRepository productRepo;
    @Mock
    private CategoryRepository categoryRepo;

    private SiteBannerService service;

    @BeforeEach
    void setUp() {
        service = new SiteBannerService(repo, productRepo, categoryRepo, Clock.fixed(NOW, ZoneOffset.UTC),
                siteChanges);
    }

    private void saved(boolean enabled, String text, Instant startsAt, Instant endsAt) {
        SiteBanner banner = new SiteBanner();
        banner.setEnabled(enabled);
        banner.setText(text);
        banner.setWindow(startsAt, endsAt);
        when(repo.findById(SiteBanner.ID)).thenReturn(Optional.of(banner));
    }

    @Test
    void published_nothingSaved_isEmpty() {
        when(repo.findById(SiteBanner.ID)).thenReturn(Optional.empty());

        assertThat(service.published()).isEmpty();
    }

    @Test
    void published_off_isEmpty() {
        saved(false, "Sale", null, null);

        assertThat(service.published()).isEmpty();
    }

    @Test
    void published_endingExactlyNow_isEmpty() {
        saved(true, "Sale", null, NOW);

        assertThat(service.published()).isEmpty();
    }

    @Test
    void published_endingLater_isIncludedWithItsWindow() {
        Instant later = NOW.plusSeconds(60);
        saved(true, "Sale", NOW.minusSeconds(60), later);

        assertThat(service.published()).hasValueSatisfying(banner -> {
            assertThat(banner.text()).isEqualTo("Sale");
            assertThat(banner.endsAt()).isEqualTo(later);
            assertThat(banner.link()).isNull();
        });
    }

    @Test
    void replace_unknownProduct_throwsOnLinkIdAndSavesNothing() {
        UUID id = UUID.randomUUID();
        when(productRepo.existsById(id)).thenReturn(false);

        assertThatThrownBy(() -> service.replace(
                new UpdateBannerRequest(true, "Sale", new BannerLinkRequest("PRODUCT", id), null, null)))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> assertThat(((ValidationException) e).getErrors()).containsKey("link.id"));
        verify(repo, never()).saveAndFlush(any());
        verify(siteChanges, never()).changed(any());
    }
    @Test
    void replace_valid_savesItAndAnnouncesTheChange() {
        when(repo.findById(SiteBanner.ID)).thenReturn(Optional.empty());
        when(repo.saveAndFlush(any(SiteBanner.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.replace(new UpdateBannerRequest(true, "Closed Monday for stocktake", null, null, null));

        verify(repo).saveAndFlush(any(SiteBanner.class));
        verify(siteChanges).changed(SiteChanges.BANNER);
    }

}
