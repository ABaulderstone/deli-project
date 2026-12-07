package com.deli.backend.dashboard;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import com.deli.backend.product.entities.Product;

/**
 * Read-only queries for {@code GET /dashboard/summary}: projections, so no entities (or prices) are
 * loaded. The "needs attention" lists only look at <b>active</b> products, the ones that are (or are
 * about to be) on the storefront; an inactive product is still being prepared.
 */
public interface DashboardRepository extends Repository<Product, UUID> {

    @Query("""
            select new com.deli.backend.dashboard.ActiveCounts(
                sum(case when p.active = true then 1 else 0 end),
                sum(case when p.active = false then 1 else 0 end))
            from Product p
            """)
    ActiveCounts countProducts();

    @Query("""
            select new com.deli.backend.dashboard.ActiveCounts(
                sum(case when c.active = true then 1 else 0 end),
                sum(case when c.active = false then 1 else 0 end))
            from Category c
            """)
    ActiveCounts countCategories();

    @Query("""
            select new com.deli.backend.dashboard.ProductRef(p.id, p.name)
            from Product p
            where p.active = true and p.images is empty
            order by p.name, p.id
            """)
    List<ProductRef> findActiveWithoutImage();

    /** Blank descriptions are stored as null, but a row from before that rule could hold "". */
    @Query("""
            select new com.deli.backend.dashboard.ProductRef(p.id, p.name)
            from Product p
            where p.active = true and (p.description is null or trim(p.description) = '')
            order by p.name, p.id
            """)
    List<ProductRef> findActiveWithoutDescription();

    /** Products with at least one active variant that has no retail price. */
    @Query("""
            select new com.deli.backend.dashboard.ProductRef(p.id, p.name)
            from Product p
            where p.active = true and exists (
                select v.id from ProductVariant v where v.product = p and v.active = true and v.price is null)
            order by p.name, p.id
            """)
    List<ProductRef> findActiveWithUnpricedVariant();

    @Query("""
            select new com.deli.backend.dashboard.RecentProduct(p.id, p.name, p.active, p.updatedAt)
            from Product p
            order by p.updatedAt desc, p.id
            """)
    List<RecentProduct> findRecentlyChanged(Limit limit);
}
