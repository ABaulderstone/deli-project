import type { UseFormSetError } from "react-hook-form";
import { ApiError } from "../../../lib/api/api-error";
import { applyServerErrors } from "../../../lib/form-errors";
import {
  BANNER_FIELDS,
  type BannerValues,
} from "../components/BannerForm/schema";
import type { BannerResponse, UpdateBannerRequest } from "../types";
import { fromLocalInput, toLocalInput } from "../utils/local-datetime";

export function toBannerValues(banner: BannerResponse): BannerValues {
  const link = banner.link;
  return {
    enabled: banner.enabled,
    text: banner.text ?? "",
    linkType: link?.type ?? "",
    categoryId: link?.type === "CATEGORY" ? (link.id ?? "") : "",
    productId: link?.type === "PRODUCT" ? (link.id ?? "") : "",
    startsAt: toLocalInput(banner.startsAt),
    endsAt: toLocalInput(banner.endsAt),
  };
}

export function toUpdateBannerRequest(
  values: BannerValues,
): UpdateBannerRequest {
  const text = values.text.trim();
  const link =
    values.linkType === ""
      ? null
      : {
          type: values.linkType,
          id:
            values.linkType === "CATEGORY"
              ? values.categoryId
              : values.linkType === "PRODUCT"
                ? values.productId
                : null,
        };
  return {
    enabled: values.enabled,
    text: text || null,
    link,
    startsAt: fromLocalInput(values.startsAt),
    endsAt: fromLocalInput(values.endsAt),
  };
}

/** `link.id` (an unknown or missing target) goes on whichever picker is showing. */
export function applyBannerErrors(
  setError: UseFormSetError<BannerValues>,
  error: unknown,
  linkType: BannerValues["linkType"],
): void {
  const linkErrors =
    error instanceof ApiError ? error.fieldErrors?.["link.id"] : undefined;
  if (linkErrors && (linkType === "CATEGORY" || linkType === "PRODUCT")) {
    setError(linkType === "CATEGORY" ? "categoryId" : "productId", {
      type: "server",
      message: linkErrors.join(" "),
    });
    return;
  }
  applyServerErrors(setError, error, BANNER_FIELDS);
}

export type BannerState =
  | { kind: "off" }
  | { kind: "showing"; until: string | null }
  | { kind: "scheduled"; from: string }
  | { kind: "ended"; at: string };

/** What the website does with the saved banner right now (ignoring when it was last rebuilt). */
export function bannerState(banner: BannerResponse, now: Date): BannerState {
  if (!banner.enabled || !banner.text) return { kind: "off" };
  if (banner.endsAt && new Date(banner.endsAt) <= now) {
    return { kind: "ended", at: banner.endsAt };
  }
  if (banner.startsAt && new Date(banner.startsAt) > now) {
    return { kind: "scheduled", from: banner.startsAt };
  }
  return { kind: "showing", until: banner.endsAt };
}
