import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { PRODUCTS_KEY } from "../../products/hooks/query-keys";
import { refreshSiteBuildSoon } from "../../site-build/hooks/query-keys";
import {
  getBanner,
  getBannerProductOptions,
  getOpeningHours,
  updateBanner,
  updateOpeningHours,
} from "../api/shop-api";

export const OPENING_HOURS_KEY = ["shop", "hours"] as const;
export const BANNER_KEY = ["shop", "banner"] as const;
/** Under the products key, so product writes (which invalidate it) refresh the picker. */
export const BANNER_PRODUCT_OPTIONS_KEY = [
  ...PRODUCTS_KEY,
  "banner-options",
] as const;

export function useOpeningHours() {
  return useQuery({ queryKey: OPENING_HOURS_KEY, queryFn: getOpeningHours });
}

/**
 * The response is the saved week, so it replaces the cached one (no refetch needed). The website's
 * build status is checked again, since saving starts a rebuild.
 */
export function useUpdateOpeningHours() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: updateOpeningHours,
    onSuccess: (saved) => {
      queryClient.setQueryData(OPENING_HOURS_KEY, saved);
      // the API asks for a rebuild after saving: show "Changes waiting" on the Website card
      refreshSiteBuildSoon(queryClient);
    },
  });
}

export function useBanner() {
  return useQuery({ queryKey: BANNER_KEY, queryFn: getBanner });
}

/** The response is the saved banner (with the link's name), so it replaces the cached one. */
export function useUpdateBanner() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: updateBanner,
    onSuccess: (saved) => {
      queryClient.setQueryData(BANNER_KEY, saved);
      refreshSiteBuildSoon(queryClient);
    },
  });
}

/** Active products by name, only fetched once a product link is being chosen. */
export function useBannerProductOptions(enabled: boolean) {
  return useQuery({
    queryKey: BANNER_PRODUCT_OPTIONS_KEY,
    queryFn: getBannerProductOptions,
    enabled,
    select: (page) =>
      page.content
        .map(({ id, name }) => ({ id, name }))
        .sort((a, b) => a.name.localeCompare(b.name)),
  });
}
