import { describe, expect, it } from "vitest";
import {
  DEFAULT_LIST_PARAMS,
  hasFilters,
  parseListParams,
  toApiQuery,
  toSearchParams,
} from "./list-params";

const parse = (query: string) => parseListParams(new URLSearchParams(query));

describe("parseListParams", () => {
  it("gives the defaults for an empty query", () => {
    expect(parse("")).toEqual(DEFAULT_LIST_PARAMS);
  });

  it("reads every parameter", () => {
    expect(
      parse("q=%20brie%20&category=c1&category=c2&status=inactive&page=3"),
    ).toEqual({
      q: "brie",
      categoryIds: ["c1", "c2"],
      status: "inactive",
      page: 3,
    });
  });

  it("falls back to defaults for values it doesn't understand", () => {
    expect(parse("status=maybe&page=0")).toEqual(DEFAULT_LIST_PARAMS);
    expect(parse("page=two").page).toBe(1);
    expect(parse("page=1.5").page).toBe(1);
  });

  it("drops repeated and empty categories", () => {
    expect(parse("category=c1&category=&category=c1").categoryIds).toEqual([
      "c1",
    ]);
  });
});

describe("toSearchParams", () => {
  it("leaves defaults out, so the plain list has no query", () => {
    expect(toSearchParams(DEFAULT_LIST_PARAMS).toString()).toBe("");
  });

  it("round-trips through parseListParams", () => {
    const params = {
      q: "crème",
      categoryIds: ["c1", "c2"],
      status: "active" as const,
      page: 2,
    };
    expect(parseListParams(toSearchParams(params))).toEqual(params);
  });
});

describe("hasFilters", () => {
  it("ignores the page number", () => {
    expect(hasFilters({ ...DEFAULT_LIST_PARAMS, page: 4 })).toBe(false);
    expect(hasFilters({ ...DEFAULT_LIST_PARAMS, status: "inactive" })).toBe(
      true,
    );
  });
});

describe("toApiQuery", () => {
  it("asks for the first page of everything by default", () => {
    expect(toApiQuery(DEFAULT_LIST_PARAMS)).toBe("page=0&size=20");
  });

  it("maps the URL's state onto the API's parameters", () => {
    const query = new URLSearchParams(
      toApiQuery({
        q: "brie",
        categoryIds: ["c1", "c2"],
        status: "inactive",
        page: 3,
      }),
    );
    expect(query.get("q")).toBe("brie");
    expect(query.getAll("categoryId")).toEqual(["c1", "c2"]);
    expect(query.get("active")).toBe("false");
    expect(query.get("page")).toBe("2");
  });
});
