/**
 * The shop's details, used by the header, footer, About and Contact pages.
 *
 * Name, address, map location and phone are the client's (2026-12-09). Still to come from them:
 * an email address (`email` is a placeholder; `null` would hide it everywhere), their story for the About page, real
 * photos (public/images/shop-front.svg is a placeholder), and wording for the tagline and
 * description, which are ours for now. The site's domain is not here on purpose: it comes from
 * SITE_DOMAIN at build time. Opening hours aren't here either: staff edit them in the CRM and
 * they arrive with the catalogue (`getCatalog().hours`; the API's default week, the shop's standard
 * hours, until they do).
 */

interface SiteConfig {
  name: string;
  tagline: string;
  description: string;
  address: {
    /** as shown on the page, one line per entry */
    lines: readonly string[];
    /** the parts again, for search engines (schema.org PostalAddress) */
    street: string;
    locality: string;
    region: string;
    postcode: string;
    country: string;
    /** the shop's pin on Google Maps */
    geo: { latitude: number; longitude: number };
    /** What Google Maps searches for, for the embedded map and "Get directions". */
    mapQuery: string;
  };
  phone: { display: string; href: string };
  /** `null` until the client has an address for enquiries: every placement leaves it out */
  email: string | null;
  abn: number | null;
}

export const SITE: SiteConfig = {
  name: "European Grocery Market",
  tagline: "European groceries in North Plympton",
  description:
    "Groceries, deli goods and pantry staples from across Europe, at our shop on Hawson Avenue.",
  address: {
    lines: ["Shop 1-3, 44-52 Hawson Ave", "North Plympton SA 5037"],
    street: "Shop 1-3, 44-52 Hawson Ave",
    locality: "North Plympton",
    region: "SA",
    postcode: "5037",
    country: "AU",
    geo: { latitude: -34.9566722, longitude: 138.5482192 },
    mapQuery:
      "European Grocery Market, 44-52 Hawson Ave, North Plympton SA 5037",
  },
  phone: { display: "0400 690 566", href: "tel:+61400690566" },
  email: "hello@example.com", // PLACEHOLDER: the client is sorting out an address
  abn: 19132729809,
};

export const mapEmbedUrl = (query: string) =>
  `https://maps.google.com/maps?q=${encodeURIComponent(query)}&output=embed`;

export const directionsUrl = (query: string) =>
  `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(query)}`;
