import type {
  Attention,
  DashboardSummaryResponse,
} from "../features/dashboard/types";

const none: Attention = { count: 0, products: [] };

/** A healthy catalogue: two active products, nothing missing. Override what a test needs. */
export const dashboardSummary = (
  overrides: Partial<DashboardSummaryResponse> = {},
): DashboardSummaryResponse => ({
  products: { active: 2, inactive: 1 },
  categories: { active: 3, inactive: 0 },
  withoutImage: none,
  withoutDescription: none,
  withoutPrices: none,
  recentlyChanged: [
    {
      id: "p-brie",
      name: "Brie",
      active: true,
      updatedAt: "2026-12-07T10:15:00Z",
    },
  ],
  newEnquiries: 0,
  ...overrides,
});

/** `count` products named "Product 1", "Product 2", …; the API names at most 10. */
export const attention = (count: number): Attention => ({
  count,
  products: Array.from({ length: Math.min(count, 10) }, (_, i) => ({
    id: `p-${i + 1}`,
    name: `Product ${i + 1}`,
  })),
});
