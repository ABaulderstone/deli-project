import { siteBanner, type SiteBanner } from "../banner";
import {
  hoursRows,
  openingHoursSpecification,
  type HoursRow,
  type OpeningHoursSpecification,
} from "../opening-hours";
import { slugify } from "../slugify";
import type { PublicCatalog, UnitOfMeasure } from "./schema";

/**
 * The catalogue as the pages use it: the API's response plus what the site derives from it
 * (links, variant slugs for `#hash` links, readable sizes, a flat product list). Pages never
 * read the raw response.
 */
export interface Variant {
  label: string;
  /** Unique within its product; the product page's `#hash` selects it. */
  slug: string;
  /** e.g. "250 g", or null when the variant has no size. */
  size: string | null;
}

export interface Image {
  url: string;
  alt: string;
}

export interface CategoryRef {
  name: string;
  slug: string;
  href: string;
}

export interface Product {
  name: string;
  slug: string;
  description: string | null;
  href: string;
  category: CategoryRef;
  variants: Variant[];
  image: Image | null;
  /** Position in display order across the whole catalogue (category order, then product). */
  position: number;
}

export interface Category extends CategoryRef {
  products: Product[];
}

export interface Catalog {
  categories: Category[];
  /** Every product, in display order. */
  products: Product[];
  /** The shop's week for display, days with the same hours grouped. */
  hours: HoursRow[];
  /** The open days for the shop's JSON-LD. */
  hoursSpecification: OpeningHoursSpecification[];
  /** The banner across the top of every page, or null. */
  banner: SiteBanner | null;
}

export const PRODUCTS_HREF = "/products";
export const categoryHref = (categorySlug: string) =>
  `${PRODUCTS_HREF}/${categorySlug}`;
export const productHref = (categorySlug: string, productSlug: string) =>
  `${categoryHref(categorySlug)}/${productSlug}`;

const bySortOrder = <T extends { sortOrder: number }>(items: T[]) =>
  [...items].sort((a, b) => a.sortOrder - b.sortOrder);

/** `now` is the build's time, for leaving out a banner that has already ended. */
export function buildCatalog(
  source: PublicCatalog,
  now: Date = new Date(),
): Catalog {
  let position = 0;
  // the API sends display order already; categories and products keep it as sent
  const categories = source.categories.map((category): Category => {
    const ref: CategoryRef = {
      name: category.name,
      slug: category.slug,
      href: categoryHref(category.slug),
    };
    const products = category.products.map((product): Product => {
      const variants = bySortOrder(product.variants);
      const slugs = variantSlugs(variants.map((variant) => variant.label));
      const [image] = bySortOrder(product.images);
      return {
        name: product.name,
        slug: product.slug,
        description: product.description?.trim() || null,
        href: productHref(category.slug, product.slug),
        category: ref,
        variants: variants.map((variant, i) => ({
          label: variant.label,
          slug: slugs[i],
          size: formatUnitSize(variant.unitSize, variant.unitSizeUom),
        })),
        image: image ? { url: image.url, alt: image.alt } : null,
        position: position++,
      };
    });
    return { ...ref, products };
  });
  const products = categories.flatMap((category) => category.products);
  return {
    categories,
    products,
    hours: hoursRows(source.hours),
    hoursSpecification: openingHoursSpecification(source.hours),
    banner: siteBanner(
      source.banner,
      {
        productHref: (slug) => products.find((p) => p.slug === slug)?.href,
        categoryHref: (slug) => categories.find((c) => c.slug === slug)?.href,
      },
      now,
    ),
  };
}

/**
 * Slugs for a product's variant labels, in order. Labels are unique per product ignoring case,
 * but two can still slugify alike ("Large!" and "large") or to nothing ("寿司"), so clashes get
 * "-2", "-3"… and empty ones "option-N" (N is the variant's position, from 1).
 */
export function variantSlugs(labels: string[]): string[] {
  const used = new Set<string>();
  return labels.map((label, i) => {
    const base = slugify(label) || `option-${i + 1}`;
    let slug = base;
    for (let n = 2; used.has(slug); n++) slug = `${base}-${n}`;
    used.add(slug);
    return slug;
  });
}

/** "250.00" → "250", "1.50" → "1.5". String work only: decimals are never floats. */
export const trimDecimal = (value: string) => value.replace(/\.?0+$/, "");

const isOne = (amount: string) => amount === "1";

/** A readable size: "250 g", "1.5 kg", "Pack of 4", "2 slices". Null when there's no size. */
export function formatUnitSize(
  unitSize: string | null,
  unit: UnitOfMeasure | null,
): string | null {
  if (unitSize === null || unit === null) return null;
  const amount = trimDecimal(unitSize);
  switch (unit) {
    case "G":
      return `${amount} g`;
    case "KG":
      return `${amount} kg`;
    case "ML":
      return `${amount} ml`;
    case "L":
      return `${amount} L`;
    case "EACH":
      return isOne(amount) ? "Single item" : `${amount} items`;
    case "SLICE":
      return isOne(amount) ? "1 slice" : `${amount} slices`;
    case "PACK":
      return `Pack of ${amount}`;
  }
}

/**
 * Whether a variant's size adds anything to its label, so "250 g" labelled "250 g" isn't shown
 * twice, but "Half wheel" still shows "1.5 kg".
 */
export const sizeAddsToLabel = (variant: Variant) =>
  variant.size !== null &&
  variant.size.replace(/\s/g, "").toLowerCase() !==
    variant.label.replace(/\s/g, "").toLowerCase();
