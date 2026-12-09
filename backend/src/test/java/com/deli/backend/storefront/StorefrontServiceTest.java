package com.deli.backend.storefront;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.deli.backend.product.entities.UnitOfMeasure;
import com.deli.backend.shop.OpeningHoursService;
import com.deli.backend.shop.SiteBannerService;
import com.deli.backend.shop.entities.OpeningHours;
import com.deli.backend.storage.ImageStorage;
import com.deli.backend.storefront.dtos.PublicCatalog;
import com.deli.backend.storefront.dtos.PublicCategory;
import com.deli.backend.storefront.dtos.PublicImage;
import com.deli.backend.storefront.dtos.PublicOpeningHours;
import com.deli.backend.storefront.dtos.PublicProduct;
import com.deli.backend.storefront.dtos.PublicVariant;

@ExtendWith(MockitoExtension.class)
class StorefrontServiceTest {

    @Mock
    private StorefrontRepository repo;
    @Mock
    private ImageStorage imageStorage;
    @Mock
    private OpeningHoursService openingHoursService;
    @Mock
    private SiteBannerService siteBannerService;

    @InjectMocks
    private StorefrontService service;

    private static CatalogRow row(String category, String product, String variant) {
        return new CatalogRow(category, category.toLowerCase(), 0, product, product.toLowerCase(), null, null,
                variant, null, null, 0, null, null, null);
    }

    private static CatalogRow rowWithImage(String product, String variant, String key, String altText) {
        return new CatalogRow("Cheese", "cheese", 0, product, product.toLowerCase(), null, null, variant, null, null, 0,
                key, altText, 0);
    }

    @Test
    void catalog_noRows_isEmpty() {
        when(repo.findVisibleRows()).thenReturn(List.of());

        assertThat(service.catalog()).isEqualTo(new PublicCatalog(List.of(), List.of(), null));
    }

    @Test
    void catalog_groupsRowsKeepingTheirOrder() {
        when(repo.findVisibleRows()).thenReturn(List.of(
                row("Cheese", "Comte", "Standard"),
                row("Cheese", "Brie", "Small"),
                row("Cheese", "Brie", "Large"),
                row("Olives", "Kalamata", "Jar")));

        PublicCatalog catalog = service.catalog();

        assertThat(catalog.categories()).extracting(PublicCategory::slug).containsExactly("cheese", "olives");
        PublicCategory cheese = catalog.categories().get(0);
        assertThat(cheese.products()).extracting(PublicProduct::slug).containsExactly("comte", "brie");
        assertThat(cheese.products().get(1).variants()).extracting(PublicVariant::label)
                .containsExactly("Small", "Large");
    }

    @Test
    void catalog_formatsUnitSizeAndDefaultsMissingSortOrder() {
        when(repo.findVisibleRows()).thenReturn(List.of(new CatalogRow("Cheese", "cheese", 3, "Brie", "brie",
                "Soft", null, "200 g", new BigDecimal("200"), UnitOfMeasure.G, 1, null, null, null)));

        PublicProduct brie = service.catalog().categories().get(0).products().get(0);

        assertThat(brie.sortOrder()).isZero();
        assertThat(brie.description()).isEqualTo("Soft");
        assertThat(brie.variants()).containsExactly(new PublicVariant("200 g", "200.00", UnitOfMeasure.G, 1));
        assertThat(brie.images()).isEmpty();
    }

    @Test
    void catalog_imageGetsItsPublicUrlAndOnlyOnePerProduct() {
        when(imageStorage.publicUrl("abc.png")).thenReturn("https://blobs.test/product-images/abc.png");
        when(repo.findVisibleRows()).thenReturn(List.of(
                rowWithImage("Brie", "Small", "abc.png", "A wedge of brie"),
                rowWithImage("Brie", "Large", "abc.png", "A wedge of brie")));

        PublicProduct brie = service.catalog().categories().get(0).products().get(0);

        assertThat(brie.images()).containsExactly(
                new PublicImage("https://blobs.test/product-images/abc.png", "A wedge of brie", 0));
    }

    @Test
    void catalog_imageWithoutAltText_usesTheProductName() {
        when(imageStorage.publicUrl("abc.png")).thenReturn("https://blobs.test/product-images/abc.png");
        when(repo.findVisibleRows()).thenReturn(List.of(rowWithImage("Brie", "Small", "abc.png", null)));

        PublicProduct brie = service.catalog().categories().get(0).products().get(0);

        assertThat(brie.images()).extracting(PublicImage::alt).containsExactly("Brie");
    }

    @Test
    void catalog_includesTheWeeksHoursAsHhMmWithClosedDaysNull() {
        when(repo.findVisibleRows()).thenReturn(List.of());
        OpeningHours monday = new OpeningHours(DayOfWeek.MONDAY);
        monday.setHours(LocalTime.of(8, 30), LocalTime.of(17, 0));
        OpeningHours sunday = new OpeningHours(DayOfWeek.SUNDAY);
        when(openingHoursService.week()).thenReturn(List.of(monday, sunday));

        assertThat(service.catalog().hours()).containsExactly(
                new PublicOpeningHours("MONDAY", "08:30", "17:00"),
                new PublicOpeningHours("SUNDAY", null, null));
    }
}
