/**
 * The shop's details, used by the header, footer, About and Contact pages.
 *
 * ⚠️ PLACEHOLDERS: the client hasn't supplied any of this yet (2026-12-07). Replace every value
 * here, and the photo at public/images/shop-front.svg, before launch. The site's domain is not
 * here on purpose: it comes from SITE_DOMAIN at build time.
 */
export const SITE = {
  name: "The Deli",
  tagline: "Cheese, charcuterie and good things for the table",
  description:
    "A neighbourhood delicatessen: farmhouse cheeses, cured meats, fresh bread and a well-stocked pantry.",
  address: {
    lines: ["12 Example Street", "Exampletown"],
    /** What Google Maps searches for, for the embedded map and "Get directions". */
    mapQuery: "Borough Market, London",
  },
  phone: { display: "01234 567 890", href: "tel:+441234567890" },
  email: "hello@example.com",
  hours: [
    { days: "Monday to Friday", time: "8am to 6pm" },
    { days: "Saturday", time: "8am to 5pm" },
    { days: "Sunday", time: "9am to 2pm" },
  ],
} as const;

export const mapEmbedUrl = (query: string) =>
  `https://maps.google.com/maps?q=${encodeURIComponent(query)}&output=embed`;

export const directionsUrl = (query: string) =>
  `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(query)}`;
