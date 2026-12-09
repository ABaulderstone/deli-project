import { api } from "../../../lib/api/client";
import type { OpeningHoursResponse, UpdateOpeningHoursRequest } from "../types";

/** The shop's opening hours (published on the storefront at its next build). */

export const getOpeningHours = () =>
  api.get<OpeningHoursResponse>("/shop/hours");

export const updateOpeningHours = (request: UpdateOpeningHoursRequest) =>
  api.put<OpeningHoursResponse>("/shop/hours", request);
