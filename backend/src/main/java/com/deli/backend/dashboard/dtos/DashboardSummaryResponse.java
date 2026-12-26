package com.deli.backend.dashboard.dtos;

import java.util.List;

import com.deli.backend.dashboard.ActiveCounts;
import com.deli.backend.dashboard.ProductRef;
import com.deli.backend.dashboard.RecentProduct;

/**
 * {@code GET /dashboard/summary}: staff only. The "needs attention" groups cover active products;
 * each has the full {@code count} and the first {@code products} by name (at most 10), so the CRM
 * can say "and N more". {@code newEnquiries} counts enquiries still marked {@code NEW}.
 */
public record DashboardSummaryResponse(Counts products, Counts categories, Attention withoutImage,
        Attention withoutDescription, Attention withoutPrices, List<RecentProduct> recentlyChanged,
        long newEnquiries) {

    public record Counts(long active, long inactive) {
        public static Counts from(ActiveCounts counts) {
            return new Counts(counts.activeOrZero(), counts.inactiveOrZero());
        }
    }

    public record Attention(long count, List<ProductRef> products) {
    }
}
