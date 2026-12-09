import { api } from "../../../lib/api/client";
import type { PageResponse } from "../../../lib/api/page";
import type { ProductResponse } from "../../products/types";
import type {
  BannerResponse,
  OpeningHoursResponse,
  UpdateBannerRequest,
  UpdateOpeningHoursRequest,
} from "../types";

/** The shop's opening hours (published on the storefront at its next build). */

export const getOpeningHours = () =>
  api.get<OpeningHoursResponse>("/shop/hours");

export const updateOpeningHours = (request: UpdateOpeningHoursRequest) =>
  api.put<OpeningHoursResponse>("/shop/hours", request);

export const getBanner = () => api.get<BannerResponse>("/shop/banner");

export const updateBanner = (request: UpdateBannerRequest) =>
  api.put<BannerResponse>("/shop/banner", request);

/**
 * Active products for the banner's link picker: the first 100 by sort order (the API's page limit),
 * which covers a deli's catalogue. A bigger catalogue would need a searchable picker.
 */
export const getBannerProductOptions = () =>
  api.get<PageResponse<ProductResponse>>("/products?active=true&size=100");
