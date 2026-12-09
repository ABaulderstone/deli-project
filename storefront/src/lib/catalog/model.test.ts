import { describe, expect, it } from "vitest";
import {
  buildCatalog,
  formatUnitSize,
  sizeAddsToLabel,
  trimDecimal,
  variantSlugs,
} from "./model";
import type { PublicCatalog } from "./schema";

const source: PublicCatalog = {
  categories: [
    {
      name: "Cheese",
      slug: "cheese",
      sortOrder: 0,
      products: [
        {
          name: "Brie",
          slug: "brie",
          description: "  ",
          sortOrder: 0,
          variants: [
            {
              label: "Half wheel",
              unitSize: "1.50",
              unitSizeUom: "KG",
              sortOrder: 1,
            },
            {
              label: "200 g",
              unitSize: "200.00",
              unitSizeUom: "G",
              sortOrder: 0,
            },
          ],
          images: [
            { url: "https://img.test/2.jpg", alt: "Second", sortOrder: 1 },
            { url: "https://img.test/1.jpg", alt: "First", sortOrder: 0 },
          ],
        },
      ],
    },
    {
      name: "Bread & Bakery",
      slug: "bread-bakery",
      sortOrder: 1,
      products: [
        {
          name: "Baguette",
          slug: "baguette",
          description: "Crusty.",
          sortOrder: 0,
          variants: [
            {
              label: "Standard",
              unitSize: null,
              unitSizeUom: null,
              sortOrder: 0,
            },
          ],
          images: [],
        },
      ],
    },
  ],
  hours: [
    { day: "MONDAY", opens: "08:00", closes: "18:00" },
    { day: "TUESDAY", opens: "08:00", closes: "18:00" },
    { day: "WEDNESDAY", opens: "08:00", closes: "18:00" },
    { day: "THURSDAY", opens: "08:00", closes: "18:00" },
    { day: "FRIDAY", opens: "08:00", closes: "18:00" },
    { day: "SATURDAY", opens: "09:00", closes: "13:00" },
    { day: "SUNDAY", opens: null, closes: null },
  ],
  banner: {
    text: "Brie of the week",
    link: { type: "PRODUCT", slug: "brie" },
    startsAt: null,
    endsAt: null,
  },
};

describe("buildCatalog", () => {
  const catalog = buildCatalog(source);
  const [brie, baguette] = catalog.products;

  it("groups the opening hours for display and lists open days for JSON-LD", () => {
    expect(catalog.hours).toEqual([
      { days: "Monday to Friday", time: "8am to 6pm" },
      { days: "Saturday", time: "9am to 1pm" },
      { days: "Sunday", time: "Closed" },
    ]);
    expect(catalog.hoursSpecification.map((s) => s.opens)).toEqual([
      "08:00",
      "09:00",
    ]);
  });

  it("links the banner to the product's page", () => {
    expect(catalog.banner).toMatchObject({
      text: "Brie of the week",
      href: "/products/cheese/brie",
      startedAtBuild: true,
    });
  });

  it("has no hours rows when the hours haven't been set", () => {
    expect(buildCatalog({ ...source, hours: [] }).hours).toEqual([]);
  });

  it("links categories and products under /products", () => {
    expect(catalog.categories.map((category) => category.href)).toEqual([
      "/products/cheese",
      "/products/bread-bakery",
    ]);
    expect(brie.href).toBe("/products/cheese/brie");
    expect(baguette.category).toEqual({
      name: "Bread & Bakery",
      slug: "bread-bakery",
      href: "/products/bread-bakery",
    });
  });

  it("lists every product flat, numbered in display order", () => {
    expect(
      catalog.products.map((product) => [product.slug, product.position]),
    ).toEqual([
      ["brie", 0],
      ["baguette", 1],
    ]);
  });

  it("orders variants, gives them slugs and readable sizes", () => {
    expect(brie.variants).toEqual([
      { label: "200 g", slug: "200-g", size: "200 g" },
      { label: "Half wheel", slug: "half-wheel", size: "1.5 kg" },
    ]);
    expect(baguette.variants).toEqual([
      { label: "Standard", slug: "standard", size: null },
    ]);
  });

  it("uses the first image, or none", () => {
    expect(brie.image).toEqual({ url: "https://img.test/1.jpg", alt: "First" });
    expect(baguette.image).toBeNull();
  });

  it("treats a blank description as none", () => {
    expect(brie.description).toBeNull();
    expect(baguette.description).toBe("Crusty.");
  });
});

describe("variantSlugs", () => {
  it("slugifies labels like the backend", () => {
    expect(variantSlugs(["250 g", "Crème 1 L"])).toEqual([
      "250-g",
      "creme-1-l",
    ]);
  });

  it("numbers labels that slugify alike", () => {
    expect(variantSlugs(["Large", "Large!", "large?"])).toEqual([
      "large",
      "large-2",
      "large-3",
    ]);
  });

  it("names labels that slugify to nothing by their position", () => {
    expect(variantSlugs(["寿司", "Tray", "!!!"])).toEqual([
      "option-1",
      "tray",
      "option-3",
    ]);
  });
});

describe("formatUnitSize", () => {
  it.each([
    ["250.00", "G", "250 g"],
    ["1.50", "KG", "1.5 kg"],
    ["280.00", "ML", "280 ml"],
    ["1.00", "L", "1 L"],
    ["0.75", "L", "0.75 L"],
    ["10.00", "G", "10 g"],
    ["1.00", "EACH", "Single item"],
    ["6.00", "EACH", "6 items"],
    ["1.00", "SLICE", "1 slice"],
    ["2.00", "SLICE", "2 slices"],
    ["4.00", "PACK", "Pack of 4"],
  ] as const)("shows %s %s as %j", (size, unit, expected) => {
    expect(formatUnitSize(size, unit)).toBe(expected);
  });

  it("is null without a size", () => {
    expect(formatUnitSize(null, null)).toBeNull();
  });
});

describe("trimDecimal", () => {
  it.each([
    ["250.00", "250"],
    ["100.00", "100"],
    ["1.50", "1.5"],
    ["0.05", "0.05"],
  ])("trims %s to %s", (value, expected) => {
    expect(trimDecimal(value)).toBe(expected);
  });
});

describe("sizeAddsToLabel", () => {
  it("is false when the label already says the size", () => {
    expect(
      sizeAddsToLabel({ label: "250 g", slug: "250-g", size: "250 g" }),
    ).toBe(false);
    expect(sizeAddsToLabel({ label: "1L", slug: "1l", size: "1 L" })).toBe(
      false,
    );
  });

  it("is true when the size tells you something new", () => {
    expect(
      sizeAddsToLabel({
        label: "Half wheel",
        slug: "half-wheel",
        size: "1.5 kg",
      }),
    ).toBe(true);
  });

  it("is false without a size", () => {
    expect(
      sizeAddsToLabel({ label: "Standard", slug: "standard", size: null }),
    ).toBe(false);
  });
});
