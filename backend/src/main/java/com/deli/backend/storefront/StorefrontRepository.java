package com.deli.backend.storefront;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import com.deli.backend.product.entities.ProductVariant;

/** Read-only queries for {@code /public/**}. A plain {@link Repository}: no save or delete here. */
public interface StorefrontRepository extends Repository<ProductVariant, UUID> {

    /**
     * Every visible variant, one row each, in display order. The visibility rules live in the
     * inner joins and the WHERE clause:
     * <ul>
     * <li>inactive variants are skipped;</li>
     * <li>an inactive product, or one with no active variant, has no rows;</li>
     * <li>an inactive category, or one with no visible product, has no rows.</li>
     * </ul>
     * Ties are broken by name and then slug (unique), so the order is stable between builds. The
     * image comes from a left join: a product has at most one (unique index), so it doesn't
     * multiply the rows.
     */
    @Query("""
            select new com.deli.backend.storefront.CatalogRow(
                c.name, c.slug, c.sortOrder,
                p.name, p.slug, p.description, p.sortOrder,
                v.label, v.unitSize, v.unitSizeUom, v.sortOrder,
                i.storageKey, i.altText, i.sortOrder)
            from ProductVariant v
                join v.product p
                join p.category c
                left join p.images i
            where v.active = true and p.active = true and c.active = true
            order by c.sortOrder, c.name, c.slug, p.sortOrder, p.name, p.slug, v.sortOrder, v.label
            """)
    List<CatalogRow> findVisibleRows();
}
