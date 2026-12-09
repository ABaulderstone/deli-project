package com.deli.backend.storefront;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.deli.backend.common.utils.Decimals;
import com.deli.backend.shop.OpeningHoursService;
import com.deli.backend.shop.OpeningTimes;
import com.deli.backend.shop.SiteBannerService;
import com.deli.backend.storefront.dtos.PublicCatalog;
import com.deli.backend.storage.ImageStorage;
import com.deli.backend.storefront.dtos.PublicCategory;
import com.deli.backend.storefront.dtos.PublicImage;
import com.deli.backend.storefront.dtos.PublicOpeningHours;
import com.deli.backend.storefront.dtos.PublicProduct;
import com.deli.backend.storefront.dtos.PublicVariant;

/** Builds the public catalog. Read-only; everything it returns is world-readable. */
@Service
public class StorefrontService {

    private final StorefrontRepository repo;
    private final ImageStorage imageStorage;
    private final OpeningHoursService openingHoursService;
    private final SiteBannerService siteBannerService;

    public StorefrontService(StorefrontRepository repo, ImageStorage imageStorage,
            OpeningHoursService openingHoursService, SiteBannerService siteBannerService) {
        this.repo = repo;
        this.imageStorage = imageStorage;
        this.openingHoursService = openingHoursService;
        this.siteBannerService = siteBannerService;
    }

    /**
     * One query (rows already filtered and ordered), grouped into categories → products →
     * variants, keeping the rows' order. Slugs are unique, so they key the grouping.
     */
    @Transactional(readOnly = true)
    public PublicCatalog catalog() {
        Map<String, CategoryBuilder> categories = new LinkedHashMap<>();
        for (CatalogRow row : repo.findVisibleRows()) {
            categories.computeIfAbsent(row.categorySlug(), slug -> new CategoryBuilder(row))
                    .products.computeIfAbsent(row.productSlug(), slug -> new ProductBuilder(row, image(row)))
                    .variants.add(new PublicVariant(row.variantLabel(), Decimals.toApiString(row.unitSize()),
                            row.unitSizeUom(), row.variantSortOrder()));
        }
        return new PublicCatalog(categories.values().stream().map(CategoryBuilder::build).toList(), hours(),
                siteBannerService.published().orElse(null));
    }

    /** The shop's week, Monday first (the default week until staff save their own). */
    private List<PublicOpeningHours> hours() {
        return openingHoursService.week().stream()
                .map(day -> new PublicOpeningHours(day.getDay().name(), OpeningTimes.format(day.getOpensAt()),
                        OpeningTimes.format(day.getClosesAt())))
                .toList();
    }

    /** The row's image, with the product name standing in for missing alt text. */
    private List<PublicImage> image(CatalogRow row) {
        if (row.imageKey() == null) {
            return List.of();
        }
        String alt = row.imageAltText() != null ? row.imageAltText() : row.productName();
        return List.of(new PublicImage(imageStorage.publicUrl(row.imageKey()), alt,
                row.imageSortOrder() == null ? 0 : row.imageSortOrder()));
    }

    private static final class CategoryBuilder {
        private final CatalogRow first;
        private final Map<String, ProductBuilder> products = new LinkedHashMap<>();

        CategoryBuilder(CatalogRow first) {
            this.first = first;
        }

        PublicCategory build() {
            return new PublicCategory(first.categoryName(), first.categorySlug(), first.categorySortOrder(),
                    products.values().stream().map(ProductBuilder::build).toList());
        }
    }

    private static final class ProductBuilder {
        private final CatalogRow first;
        private final List<PublicVariant> variants = new ArrayList<>();
        private final List<PublicImage> images;

        ProductBuilder(CatalogRow first, List<PublicImage> images) {
            this.first = first;
            this.images = images;
        }

        PublicProduct build() {
            return new PublicProduct(first.productName(), first.productSlug(), first.productDescription(),
                    first.productSortOrder() == null ? 0 : first.productSortOrder(), List.copyOf(variants), images);
        }
    }
}
