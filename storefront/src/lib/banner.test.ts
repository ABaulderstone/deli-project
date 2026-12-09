import { describe, expect, it } from "vitest";
import {
  bannerId,
  bannerVisible,
  HOURS_HREF,
  siteBanner,
  type BannerLinks,
} from "./banner";
import type { PublicBanner } from "./catalog/schema";

const now = new Date("2026-12-20T00:00:00Z");

const links: BannerLinks = {
  productHref: (slug) =>
    slug === "brie" ? "/products/cheese/brie" : undefined,
  categoryHref: (slug) => (slug === "cheese" ? "/products/cheese" : undefined),
};

const banner = (overrides: Partial<PublicBanner> = {}): PublicBanner => ({
  text: "Extended Christmas hours",
  link: null,
  startsAt: null,
  endsAt: null,
  ...overrides,
});

describe("siteBanner", () => {
  it("is null without a banner, or once it has ended", () => {
    expect(siteBanner(null, links, now)).toBeNull();
    expect(
      siteBanner(banner({ endsAt: "2026-12-20T00:00:00Z" }), links, now),
    ).toBeNull();
  });

  it("links to a product, a category or the hours", () => {
    expect(
      siteBanner(
        banner({ link: { type: "PRODUCT", slug: "brie" } }),
        links,
        now,
      )?.href,
    ).toBe("/products/cheese/brie");
    expect(
      siteBanner(
        banner({ link: { type: "CATEGORY", slug: "cheese" } }),
        links,
        now,
      )?.href,
    ).toBe("/products/cheese");
    expect(
      siteBanner(banner({ link: { type: "HOURS", slug: null } }), links, now)
        ?.href,
    ).toBe(HOURS_HREF);
  });

  it("drops a link to something that isn't on the site, keeping the message", () => {
    const result = siteBanner(
      banner({ link: { type: "PRODUCT", slug: "gone" } }),
      links,
      now,
    );
    expect(result).toMatchObject({
      text: "Extended Christmas hours",
      href: null,
    });
  });

  it("notes whether it had started at build time", () => {
    expect(siteBanner(banner(), links, now)?.startedAtBuild).toBe(true);
    expect(
      siteBanner(banner({ startsAt: "2026-12-21T00:00:00Z" }), links, now)
        ?.startedAtBuild,
    ).toBe(false);
  });
});

describe("bannerId", () => {
  it("is stable for the same text and differs for different text", () => {
    expect(bannerId("Sale")).toBe(bannerId("Sale"));
    expect(bannerId("Sale")).not.toBe(bannerId("Sale!"));
  });
});

describe("bannerVisible", () => {
  const b = {
    id: "abc",
    startsAt: "2026-12-20T00:00:00Z",
    endsAt: "2026-12-27T00:00:00Z",
  };
  const at = (iso: string) => Date.parse(iso);

  it("shows from the start up to (not including) the end", () => {
    expect(bannerVisible(b, at("2026-12-19T23:59:59Z"), null)).toBe(false);
    expect(bannerVisible(b, at("2026-12-20T00:00:00Z"), null)).toBe(true);
    expect(bannerVisible(b, at("2026-12-27T00:00:00Z"), null)).toBe(false);
  });

  it("shows any time without dates, unless this message was dismissed", () => {
    const open = { id: "abc", startsAt: null, endsAt: null };
    expect(bannerVisible(open, 0, null)).toBe(true);
    expect(bannerVisible(open, 0, "abc")).toBe(false);
    expect(bannerVisible(open, 0, "older-message")).toBe(true);
  });
});
