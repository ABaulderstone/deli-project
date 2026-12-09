import { describe, expect, it } from "vitest";
import { bannerSchema } from "../components/BannerForm/schema";
import type { BannerResponse } from "../types";
import { fromLocalInput, toLocalInput } from "../utils/local-datetime";
import {
  bannerState,
  toBannerValues,
  toUpdateBannerRequest,
} from "./banner-mappers";

const banner = (overrides: Partial<BannerResponse> = {}): BannerResponse => ({
  enabled: true,
  text: "Extended Christmas hours",
  link: null,
  startsAt: null,
  endsAt: null,
  ...overrides,
});

describe("local date-times", () => {
  it("round-trips an instant through a datetime-local value", () => {
    const iso = "2026-12-20T09:30:00.000Z";
    expect(fromLocalInput(toLocalInput(iso))).toBe(iso);
  });

  it("treats empty as none", () => {
    expect(toLocalInput(null)).toBe("");
    expect(fromLocalInput("")).toBeNull();
  });
});

describe("toBannerValues / toUpdateBannerRequest", () => {
  it("keeps a product link's id under productId and sends it back as the link", () => {
    const values = toBannerValues(
      banner({ link: { type: "PRODUCT", id: "p-brie", name: "Brie" } }),
    );

    expect(values).toMatchObject({
      linkType: "PRODUCT",
      productId: "p-brie",
      categoryId: "",
    });
    expect(toUpdateBannerRequest(values).link).toEqual({
      type: "PRODUCT",
      id: "p-brie",
    });
  });

  it("sends no link, no text and no dates when they're empty, and the hours link without an id", () => {
    const values = toBannerValues(banner({ enabled: false, text: null }));

    expect(toUpdateBannerRequest(values)).toEqual({
      enabled: false,
      text: null,
      link: null,
      startsAt: null,
      endsAt: null,
    });
    expect(
      toUpdateBannerRequest({ ...values, linkType: "HOURS", productId: "x" })
        .link,
    ).toEqual({ type: "HOURS", id: null });
  });

  it("trims the text", () => {
    const values = { ...toBannerValues(banner()), text: "  Sale  " };
    expect(toUpdateBannerRequest(values).text).toBe("Sale");
  });
});

describe("bannerSchema", () => {
  const valid = toBannerValues(banner());
  const issue = (values: typeof valid) =>
    bannerSchema.safeParse(values).error?.issues[0];

  it("needs text while the banner is on, but not while it's off", () => {
    expect(issue({ ...valid, text: " " })).toMatchObject({ path: ["text"] });
    expect(
      bannerSchema.safeParse({ ...valid, enabled: false, text: "" }).success,
    ).toBe(true);
  });

  it("caps the text at 120 characters", () => {
    expect(issue({ ...valid, text: "x".repeat(121) })?.message).toBe(
      "Use at most 120 characters",
    );
  });

  it("needs a target for a category or product link", () => {
    expect(issue({ ...valid, linkType: "PRODUCT" })).toMatchObject({
      path: ["productId"],
      message: "Choose a product",
    });
    expect(issue({ ...valid, linkType: "CATEGORY" })).toMatchObject({
      path: ["categoryId"],
    });
  });

  it("needs the end after the start", () => {
    expect(
      issue({
        ...valid,
        startsAt: "2026-12-20T09:00",
        endsAt: "2026-12-20T09:00",
      }),
    ).toMatchObject({ path: ["endsAt"] });
  });
});

describe("bannerState", () => {
  const now = new Date("2026-12-20T00:00:00Z");

  it("is off when switched off or without text", () => {
    expect(bannerState(banner({ enabled: false }), now).kind).toBe("off");
    expect(bannerState(banner({ text: null }), now).kind).toBe("off");
  });

  it("is showing inside its window (or with none), scheduled before it and ended after", () => {
    expect(bannerState(banner(), now)).toEqual({
      kind: "showing",
      until: null,
    });
    expect(
      bannerState(banner({ startsAt: "2026-12-21T00:00:00Z" }), now),
    ).toEqual({ kind: "scheduled", from: "2026-12-21T00:00:00Z" });
    expect(
      bannerState(banner({ endsAt: "2026-12-20T00:00:00Z" }), now),
    ).toEqual({ kind: "ended", at: "2026-12-20T00:00:00Z" });
  });
});
