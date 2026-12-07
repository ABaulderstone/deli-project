import { useQuery } from "@tanstack/react-query";
import { getDashboardSummary } from "../api/dashboard-api";

export const DASHBOARD_SUMMARY_KEY = ["dashboard", "summary"] as const;

/**
 * Refetched every time the dashboard mounts (`staleTime: 0`) instead of being invalidated by
 * every product, variant, image and category write: the numbers depend on all of them, and it's
 * one cheap request. The cached summary shows meanwhile, so going back to it doesn't flash a
 * spinner.
 */
export function useDashboardSummary() {
  return useQuery({
    queryKey: DASHBOARD_SUMMARY_KEY,
    queryFn: getDashboardSummary,
    staleTime: 0,
  });
}
