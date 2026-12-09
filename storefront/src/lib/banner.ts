import type { PublicBanner } from "./catalog/schema";

/**
 * The site banner as the layout uses it. The API leaves out a banner that's off or has ended; this
 * also drops one that ended before the build ran (a fixture, or a build long after the fetch), and
 * turns its link into an href using the catalogue.
 */
export interface SiteBanner {
  /** Changes when the text does, so dismissing one message doesn't hide the next. */
  id: string;
  text: string;
  /** Where it links, or null (no link, or a target that isn't on the site). */
  href: string | null;
  startsAt: string | null;
  endsAt: string | null;
  /** Whether it had started when the site was built: without JavaScript, it shows only if so. */
  startedAtBuild: boolean;
}

/** Where the opening hours are. */
export const HOURS_HREF = "/about#find-us";

export interface BannerLinks {
  /** A product's page by slug, or undefined if it isn't on the site. */
  productHref: (slug: string) => string | undefined;
  categoryHref: (slug: string) => string | undefined;
}

/** A short, stable id for a message (djb2 over its text), for remembering that it was dismissed. */
export function bannerId(text: string): string {
  let hash = 5381;
  for (let i = 0; i < text.length; i++) {
    hash = ((hash << 5) + hash + text.charCodeAt(i)) >>> 0;
  }
  return hash.toString(36);
}

export function siteBanner(
  banner: PublicBanner | null,
  links: BannerLinks,
  now: Date,
): SiteBanner | null {
  if (!banner) return null;
  if (banner.endsAt && new Date(banner.endsAt) <= now) return null;
  const link = banner.link;
  const href =
    link === null
      ? null
      : link.type === "HOURS"
        ? HOURS_HREF
        : link.slug === null
          ? null
          : ((link.type === "PRODUCT"
              ? links.productHref(link.slug)
              : links.categoryHref(link.slug)) ?? null);
  return {
    id: bannerId(banner.text),
    text: banner.text,
    href,
    startsAt: banner.startsAt,
    endsAt: banner.endsAt,
    startedAtBuild: !banner.startsAt || new Date(banner.startsAt) <= now,
  };
}

/**
 * Whether the banner shows in the browser: inside its window and not dismissed. The inline script
 * in `SiteBanner.astro` applies the same rule (it can't import), and the e2e tests check it there.
 */
export function bannerVisible(
  banner: Pick<SiteBanner, "id" | "startsAt" | "endsAt">,
  now: number,
  dismissedId: string | null,
): boolean {
  const starts = banner.startsAt ? Date.parse(banner.startsAt) : -Infinity;
  const ends = banner.endsAt ? Date.parse(banner.endsAt) : Infinity;
  return now >= starts && now < ends && dismissedId !== banner.id;
}
