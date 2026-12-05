import { describe, expect, it } from "vitest";
import {
  categoryToFormValues,
  toCreateCategoryRequest,
  toUpdateCategoryRequest,
} from "./category-mappers";
import type { CategoryFormValues } from "../components/CategoryForm/schema";

const values = (
  overrides: Partial<CategoryFormValues> = {},
): CategoryFormValues => ({
  name: "Cheese",
  slug: "cheese",
  sortOrder: "2",
  active: true,
  ...overrides,
});

describe("toCreateCategoryRequest", () => {
  it("omits a blank slug so the backend generates one", () => {
    expect(toCreateCategoryRequest(values({ slug: "   " }))).toEqual({
      name: "Cheese",
    });
  });

  it("sends an explicit slug, trimmed", () => {
    expect(
      toCreateCategoryRequest(
        values({ name: " Cheese ", slug: " fine-cheese " }),
      ),
    ).toEqual({
      name: "Cheese",
      slug: "fine-cheese",
    });
  });
});

describe("toUpdateCategoryRequest", () => {
  const original = values();

  it("sends only the fields that changed", () => {
    expect(
      toUpdateCategoryRequest(values({ name: "Fine Cheese" }), original),
    ).toEqual({ name: "Fine Cheese" });
  });

  it("sends nothing when nothing changed", () => {
    expect(toUpdateCategoryRequest(values(), original)).toEqual({});
  });

  it("ignores whitespace-only differences", () => {
    expect(
      toUpdateCategoryRequest(
        values({ name: " Cheese ", slug: "cheese ", sortOrder: " 2" }),
        original,
      ),
    ).toEqual({});
  });

  it("converts a changed sort order to a number", () => {
    expect(
      toUpdateCategoryRequest(values({ sortOrder: " 7 " }), original),
    ).toEqual({ sortOrder: 7 });
  });

  it("sends a cleared slug as an empty string, so the backend regenerates it", () => {
    expect(toUpdateCategoryRequest(values({ slug: "" }), original)).toEqual({
      slug: "",
    });
  });

  it("sends active=false when switched off", () => {
    expect(
      toUpdateCategoryRequest(values({ active: false }), original),
    ).toEqual({ active: false });
  });
});

describe("categoryToFormValues", () => {
  it("turns a category into editable form values", () => {
    expect(
      categoryToFormValues({
        id: "c1",
        name: "Cheese",
        slug: "cheese",
        sortOrder: 3,
        active: false,
        createdAt: "2026-12-01T09:00:00Z",
      }),
    ).toEqual({
      name: "Cheese",
      slug: "cheese",
      sortOrder: "3",
      active: false,
    });
  });
});
