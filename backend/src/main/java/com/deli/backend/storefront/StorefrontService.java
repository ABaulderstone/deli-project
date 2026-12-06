package com.deli.backend.storefront;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.deli.backend.common.utils.Decimals;
import com.deli.backend.storefront.dtos.PublicCatalog;
import com.deli.backend.storefront.dtos.PublicCategory;
import com.deli.backend.storefront.dtos.PublicProduct;
import com.deli.backend.storefront.dtos.PublicVariant;

/** Builds the public catalog. Read-only; everything it returns is world-readable. */
@Service
public class StorefrontService {

    private final StorefrontRepository repo;

    public StorefrontService(StorefrontRepository repo) {
        this.repo = repo;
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
                    .products.computeIfAbsent(row.productSlug(), slug -> new ProductBuilder(row))
                    .variants.add(new PublicVariant(row.variantLabel(), Decimals.toApiString(row.unitSize()),
                            row.unitSizeUom(), row.variantSortOrder()));
        }
        return new PublicCatalog(categories.values().stream().map(CategoryBuilder::build).toList());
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

        ProductBuilder(CatalogRow first) {
            this.first = first;
        }

        PublicProduct build() {
            return new PublicProduct(first.productName(), first.productSlug(), first.productDescription(),
                    first.productSortOrder() == null ? 0 : first.productSortOrder(), List.copyOf(variants));
        }
    }
}
