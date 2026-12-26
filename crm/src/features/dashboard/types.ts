/** How many rows are active and inactive. */
export interface ActiveCounts {
  active: number;
  inactive: number;
}

/** A product the dashboard links to. */
export interface ProductRef {
  id: string;
  name: string;
}

/**
 * Active products with one kind of gap. `count` is the full number; `products` names the first
 * ones by name (at most 10), so the rest are "and N more".
 */
export interface Attention {
  count: number;
  products: ProductRef[];
}

export interface RecentProduct {
  id: string;
  name: string;
  active: boolean;
  /** ISO instant: when the product, a variant or its image last changed */
  updatedAt: string;
}

/** Backend `DashboardSummaryResponse` (GET /dashboard/summary). Staff only. */
export interface DashboardSummaryResponse {
  products: ActiveCounts;
  categories: ActiveCounts;
  withoutImage: Attention;
  withoutDescription: Attention;
  /** active products with an active variant that has no retail price */
  withoutPrices: Attention;
  /** newest first, at most 5 */
  recentlyChanged: RecentProduct[];
  /** enquiries from the website still marked new (the API moves in waiting ones first) */
  newEnquiries: number;
}

export type DashboardSummary = DashboardSummaryResponse;
