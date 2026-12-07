import { describe, expect, it } from "vitest";
import {
  applyListParams,
  describeResult,
  matchesQuery,
  pageWindow,
  parseListParams,
  toSearchParams,
  toSearchText,
  type ListItem,
  type ListParams,
} from "./product-list";

const item = (
  name: string,
  categorySlug: string,
  position: number,
  description: string | null = null,
): ListItem => ({
  name,
  categorySlug,
  position,
  searchText: toSearchText(name, categorySlug, description),
});

const items = [
  item("Brie de Meaux", "cheese", 0, "Soft, bloomy rind"),
  item("Comté 24 Month", "cheese", 1),
  item("Aged Cheddar", "cheese", 2),
  item("Prosciutto di Parma", "charcuterie", 3, "Sliced to order"),
  item("Baguette", "bread-bakery", 4),
];

const params = (overrides: Partial<ListParams> = {}): ListParams => ({
  q: "",
  categories: [],
  sort: "featured",
  page: 1,
  ...overrides,
});

const names = (result: { items: ListItem[] }) =>
  result.items.map((i) => i.name);

describe("parseListParams", () => {
  const known = ["cheese", "charcuterie"];

  it("reads every parameter", () => {
    const search = new URLSearchParams(
      "q=+brie+&category=cheese&category=charcuterie&sort=name-desc&page=2",
    );
    expect(parseListParams(search, known)).toEqual({
      q: "brie",
      categories: ["cheese", "charcuterie"],
      sort: "name-desc",
      page: 2,
    });
  });

  it("falls back to the defaults for anything it doesn't recognise", () => {
    const search = new URLSearchParams(
      "category=nope&category=cheese&category=cheese&sort=price&page=0",
    );
    expect(parseListParams(search, known)).toEqual(
      params({ categories: ["cheese"] }),
    );
  });

  it.each(["-1", "1.5", "two", ""])("ignores page=%j", (page) => {
    expect(parseListParams(new URLSearchParams({ page }), known).page).toBe(1);
  });
});

describe("toSearchParams", () => {
  it("leaves the defaults out", () => {
    expect(toSearchParams(params()).toString()).toBe("");
  });

  it("round-trips through parseListParams", () => {
    const original = params({
      q: "olive oil",
      categories: ["cheese", "pantry"],
      sort: "name-asc",
      page: 3,
    });
    const search = toSearchParams(original);
    expect(search.toString()).toBe(
      "q=olive+oil&category=cheese&category=pantry&sort=name-asc&page=3",
    );
    expect(parseListParams(search, ["cheese", "pantry"])).toEqual(original);
  });
});

describe("matchesQuery", () => {
  it("ignores accents and case", () => {
    expect(matchesQuery(items[1], "COMTE")).toBe(true);
    expect(matchesQuery(items[1], "comté")).toBe(true);
  });

  it("needs every word, in any order, anywhere in the name, category or description", () => {
    expect(matchesQuery(items[0], "meaux brie")).toBe(true);
    expect(matchesQuery(items[0], "bloomy")).toBe(true);
    expect(matchesQuery(items[0], "cheese")).toBe(true);
    expect(matchesQuery(items[0], "brie cheddar")).toBe(false);
  });

  it("matches everything for a blank or symbol-only query", () => {
    expect(matchesQuery(items[0], "")).toBe(true);
    expect(matchesQuery(items[0], "&&")).toBe(true);
  });
});

describe("applyListParams", () => {
  it("keeps display order by default", () => {
    expect(names(applyListParams(items, params()))).toEqual(
      items.map((i) => i.name),
    );
  });

  it("filters by any of the chosen categories", () => {
    const result = applyListParams(
      items,
      params({ categories: ["charcuterie", "bread-bakery"] }),
    );
    expect(names(result)).toEqual(["Prosciutto di Parma", "Baguette"]);
  });

  it("combines search with the category filter", () => {
    const result = applyListParams(
      items,
      params({ q: "d", categories: ["cheese"], sort: "name-asc" }),
    );
    // "Prosciutto di Parma" has a "d" too, but isn't cheese
    expect(names(result)).toEqual(["Aged Cheddar", "Brie de Meaux"]);
  });

  it("sorts by name either way, ignoring accents", () => {
    expect(names(applyListParams(items, params({ sort: "name-asc" })))).toEqual(
      [
        "Aged Cheddar",
        "Baguette",
        "Brie de Meaux",
        "Comté 24 Month",
        "Prosciutto di Parma",
      ],
    );
    expect(
      names(applyListParams(items, params({ sort: "name-desc" })))[0],
    ).toBe("Prosciutto di Parma");
  });

  it("pages the matches", () => {
    expect(applyListParams(items, params({ page: 2 }), 2)).toMatchObject({
      total: 5,
      totalPages: 3,
      page: 2,
    });
    expect(names(applyListParams(items, params({ page: 3 }), 2))).toEqual([
      "Baguette",
    ]);
  });

  it("shows the last page for a page past the end", () => {
    const result = applyListParams(items, params({ page: 9 }), 2);
    expect(result.page).toBe(3);
    expect(names(result)).toEqual(["Baguette"]);
  });

  it("has one empty page when nothing matches", () => {
    expect(applyListParams(items, params({ q: "caviar", page: 4 }))).toEqual({
      items: [],
      total: 0,
      totalPages: 1,
      page: 1,
    });
  });
});

describe("describeResult", () => {
  it.each([
    [params({ q: "caviar" }), 12, "No products match"],
    [params({ q: "baguette" }), 12, "1 product"],
    [params(), 12, "5 products"],
    [params(), 2, "Showing 1–2 of 5 products"],
    [params({ page: 3 }), 2, "Showing 5–5 of 5 products"],
  ])("describes %j with %i per page as %j", (p, size, expected) => {
    expect(describeResult(applyListParams(items, p, size), size)).toBe(
      expected,
    );
  });
});

describe("pageWindow", () => {
  it.each([
    [1, 1, [1]],
    [1, 3, [1, 2, 3]],
    [1, 9, [1, 2, null, 9]],
    [5, 9, [1, null, 4, 5, 6, null, 9]],
    [3, 9, [1, 2, 3, 4, null, 9]],
    [4, 9, [1, 2, 3, 4, 5, null, 9]],
    [9, 9, [1, null, 8, 9]],
  ])("on page %i of %i shows %j", (page, total, expected) => {
    expect(pageWindow(page, total)).toEqual(expected);
  });
});
