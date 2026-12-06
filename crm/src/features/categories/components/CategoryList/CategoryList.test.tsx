import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import CategoryList from "./CategoryList";
import type { Category } from "../../types";

const category = (overrides: Partial<Category>): Category => ({
  id: "id",
  name: "Cheese",
  slug: "cheese",
  sortOrder: 0,
  active: true,
  createdAt: "2026-12-01T09:00:00Z",
  ...overrides,
});

const categories = [
  category({ id: "1", name: "Dairy", slug: "dairy", sortOrder: 1 }),
  category({
    id: "2",
    name: "Olives",
    slug: "olives",
    sortOrder: 2,
    active: false,
  }),
];

describe("CategoryList", () => {
  it("lists categories in the order given, with slug, order and status", () => {
    render(
      <CategoryList
        categories={categories}
        onEdit={vi.fn()}
        onDelete={vi.fn()}
      />,
    );

    const rows = within(
      screen.getByRole("list", { name: "Categories" }),
    ).getAllByRole("listitem");
    expect(rows).toHaveLength(2);
    expect(rows[0]).toHaveTextContent("Dairy/dairyOrder 1Active");
    expect(rows[1]).toHaveTextContent("Olives/olivesOrder 2Inactive");
  });

  it("names each action after its category, and reports which one was chosen", async () => {
    const user = userEvent.setup();
    const onEdit = vi.fn();
    const onDelete = vi.fn();
    render(
      <CategoryList
        categories={categories}
        onEdit={onEdit}
        onDelete={onDelete}
      />,
    );

    await user.click(screen.getByRole("button", { name: "Edit Olives" }));
    await user.click(screen.getByRole("button", { name: "Delete Dairy" }));

    expect(onEdit).toHaveBeenCalledExactlyOnceWith(categories[1]);
    expect(onDelete).toHaveBeenCalledExactlyOnceWith(categories[0]);
  });
});
