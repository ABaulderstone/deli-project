import { describe, expect, it } from "vitest";
import {
  CATEGORY_PAGE_SIZE,
  categoryPageHref,
  categoryPages,
} from "./category-pages";
import { describeResult } from "./product-list";

const numbers = (n: number) => Array.from({ length: n }, (_, i) => i + 1);

describe("categoryPages", () => {
  it("pages 12 products at a time", () => {
    expect(CATEGORY_PAGE_SIZE).toBe(12);
    const pages = categoryPages(numbers(30));
    expect(pages.map((p) => p.items.length)).toEqual([12, 12, 6]);
    expect(pages.map((p) => p.page)).toEqual([1, 2, 3]);
    expect(pages.every((p) => p.totalPages === 3 && p.total === 30)).toBe(true);
    expect(pages[2]!.items).toEqual([25, 26, 27, 28, 29, 30]);
  });

  it("keeps a small category on one page", () => {
    const pages = categoryPages(numbers(12));
    expect(pages).toHaveLength(1);
    expect(describeResult(pages[0]!)).toBe("12 products");
  });

  it("describes each page of a long category", () => {
    const pages = categoryPages(numbers(13));
    expect(pages.map((p) => describeResult(p))).toEqual([
      "Showing 1–12 of 13 products",
      "Showing 13–13 of 13 products",
    ]);
  });

  it("gives an empty category one empty page", () => {
    expect(categoryPages([])).toEqual([
      { items: [], total: 0, totalPages: 1, page: 1 },
    ]);
  });
});

describe("categoryPageHref", () => {
  it("uses the category's own URL for page 1", () => {
    expect(categoryPageHref("/products/cheese", 1)).toBe("/products/cheese");
  });

  it("adds /page/<n> after it", () => {
    expect(categoryPageHref("/products/cheese", 3)).toBe(
      "/products/cheese/page/3",
    );
  });
});
