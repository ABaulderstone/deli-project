import { screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import type { CategoryResponse } from "../../features/categories/types";
import { mockFetch, respond, signedIn } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";

const category = (overrides: Partial<CategoryResponse>): CategoryResponse => ({
  id: "id",
  name: "Cheese",
  slug: "cheese",
  sortOrder: 0,
  active: true,
  createdAt: "2026-12-01T09:00:00Z",
  ...overrides,
});

const dairy = category({
  id: "c-dairy",
  name: "Dairy",
  slug: "dairy",
  sortOrder: 1,
});
const olives = category({
  id: "c-olives",
  name: "Olives",
  slug: "olives",
  sortOrder: 2,
  active: false,
});

const list = () => screen.findByRole("list", { name: "Categories" });
const dialog = (name: string) => screen.findByRole("dialog", { name });

describe("CategoriesPage", () => {
  describe("list", () => {
    it("shows the categories from the API", async () => {
      mockFetch({
        ...signedIn(),
        "GET /categories": respond.json(200, [dairy, olives]),
      });
      renderRoute("/categories");

      const rows = within(await list()).getAllByRole("listitem");
      expect(rows.map((row) => row.querySelector("p")?.textContent)).toEqual([
        "Dairy",
        "Olives",
      ]);
      expect(rows[1]).toHaveTextContent("Inactive");
    });

    it("has an empty state", async () => {
      mockFetch({ ...signedIn(), "GET /categories": respond.json(200, []) });
      renderRoute("/categories");

      expect(await screen.findByText(/No categories yet/)).toBeInTheDocument();
    });

    it("offers a retry when loading fails", async () => {
      mockFetch({
        ...signedIn(),
        "GET /categories": [
          respond.problem(503, "http-error"),
          respond.problem(503, "http-error"), // the automatic retry
          respond.json(200, [dairy]),
        ],
      });
      const { user } = renderRoute("/categories");

      expect(
        await screen.findByText("Couldn't load categories"),
      ).toBeInTheDocument();
      await user.click(screen.getByRole("button", { name: "Try again" }));

      expect(within(await list()).getAllByRole("listitem")).toHaveLength(1);
    });
  });

  describe("add", () => {
    it("creates a category and refreshes the list", async () => {
      const created = category({
        id: "c-new",
        name: "Charcuterie",
        slug: "charcuterie",
      });
      const api = mockFetch({
        ...signedIn(),
        "GET /categories": [
          respond.json(200, [dairy]),
          respond.json(200, [dairy, created]),
        ],
        "POST /categories": respond.json(201, created),
      });
      const { user } = renderRoute("/categories");

      await user.click(
        await screen.findByRole("button", { name: "Add category" }),
      );
      const form = within(await dialog("Add category"));
      await user.type(form.getByLabelText("Name"), "Charcuterie");
      await user.click(form.getByRole("button", { name: "Save" }));

      expect(
        await within(await list()).findByText("Charcuterie"),
      ).toBeInTheDocument();
      expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
      const [post] = api.to("POST /categories");
      expect(post.body).toEqual({ name: "Charcuterie" }); // blank slug left out
      expect(post.headers["X-XSRF-TOKEN"]).toBe("test-csrf-token");
    });

    it("shows a taken slug on the slug field and keeps the dialog open", async () => {
      mockFetch({
        ...signedIn(),
        "GET /categories": respond.json(200, [dairy]),
        "POST /categories": respond.problem(409, "conflict", {
          detail: "Slug 'dairy' already exists",
        }),
      });
      const { user } = renderRoute("/categories");

      await user.click(
        await screen.findByRole("button", { name: "Add category" }),
      );
      const form = within(await dialog("Add category"));
      await user.type(form.getByLabelText("Name"), "Dairy Products");
      await user.type(form.getByLabelText("Slug"), "dairy");
      await user.click(form.getByRole("button", { name: "Save" }));

      expect(
        await form.findByText("Slug 'dairy' already exists"),
      ).toBeInTheDocument();
      expect(form.getByLabelText("Slug")).toHaveAttribute(
        "aria-invalid",
        "true",
      );
    });

    it("cancel closes the dialog without a request", async () => {
      const api = mockFetch({
        ...signedIn(),
        "GET /categories": respond.json(200, [dairy]),
      });
      const { user } = renderRoute("/categories");

      await user.click(
        await screen.findByRole("button", { name: "Add category" }),
      );
      await user.click(
        within(await dialog("Add category")).getByRole("button", {
          name: "Cancel",
        }),
      );

      expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
      expect(api.to("POST /categories")).toHaveLength(0);
    });
  });

  describe("edit", () => {
    it("sends only what changed and refreshes the list", async () => {
      const api = mockFetch({
        ...signedIn(),
        "GET /categories": [
          respond.json(200, [dairy]),
          respond.json(200, [
            { ...dairy, name: "Dairy & Eggs", active: false },
          ]),
        ],
        "PATCH /categories/c-dairy": respond.json(200, {
          ...dairy,
          name: "Dairy & Eggs",
        }),
      });
      const { user } = renderRoute("/categories");

      await user.click(
        await screen.findByRole("button", { name: "Edit Dairy" }),
      );
      const form = within(await dialog("Edit Dairy"));
      const name = form.getByLabelText("Name");
      await user.clear(name);
      await user.type(name, "Dairy & Eggs");
      await user.click(form.getByRole("switch", { name: "Active" }));
      await user.click(form.getByRole("button", { name: "Save" }));

      expect(
        await within(await list()).findByText("Dairy & Eggs"),
      ).toBeInTheDocument();
      expect(api.to("PATCH /categories/c-dairy")[0].body).toEqual({
        name: "Dairy & Eggs",
        active: false,
      });
    });

    it("closes without a request when nothing changed", async () => {
      const api = mockFetch({
        ...signedIn(),
        "GET /categories": respond.json(200, [dairy]),
      });
      const { user } = renderRoute("/categories");

      await user.click(
        await screen.findByRole("button", { name: "Edit Dairy" }),
      );
      await user.click(
        within(await dialog("Edit Dairy")).getByRole("button", {
          name: "Save",
        }),
      );

      expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
      expect(api.requests.filter((r) => r.method === "PATCH")).toHaveLength(0);
    });

    it("puts server validation errors on their fields", async () => {
      mockFetch({
        ...signedIn(),
        "GET /categories": respond.json(200, [dairy]),
        "PATCH /categories/c-dairy": respond.problem(400, "validation-error", {
          errors: { sortOrder: ["must be greater than or equal to 0"] },
        }),
      });
      const { user } = renderRoute("/categories");

      await user.click(
        await screen.findByRole("button", { name: "Edit Dairy" }),
      );
      const form = within(await dialog("Edit Dairy"));
      await user.clear(form.getByLabelText("Sort order"));
      await user.type(form.getByLabelText("Sort order"), "9");
      await user.click(form.getByRole("button", { name: "Save" }));

      expect(
        await form.findByText("must be greater than or equal to 0"),
      ).toBeInTheDocument();
    });
  });

  describe("delete", () => {
    it("asks for confirmation, then deletes and refreshes the list", async () => {
      const api = mockFetch({
        ...signedIn(),
        "GET /categories": [
          respond.json(200, [dairy, olives]),
          respond.json(200, [olives]),
        ],
        "DELETE /categories/c-dairy": respond.empty(204),
      });
      const { user } = renderRoute("/categories");

      await user.click(
        await screen.findByRole("button", { name: "Delete Dairy" }),
      );
      const confirm = within(await dialog("Delete Dairy?"));
      expect(confirm.getByText(/can't be undone/)).toBeInTheDocument();
      await user.click(
        confirm.getByRole("button", { name: "Delete category" }),
      );

      await within(await list()).findByText("Olives");
      expect(screen.queryByText("Dairy")).not.toBeInTheDocument();
      expect(api.to("DELETE /categories/c-dairy")).toHaveLength(1);
    });

    it("cancel keeps the category", async () => {
      const api = mockFetch({
        ...signedIn(),
        "GET /categories": respond.json(200, [dairy]),
      });
      const { user } = renderRoute("/categories");

      await user.click(
        await screen.findByRole("button", { name: "Delete Dairy" }),
      );
      await user.click(
        within(await dialog("Delete Dairy?")).getByRole("button", {
          name: "Cancel",
        }),
      );

      expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
      expect(api.requests.filter((r) => r.method === "DELETE")).toHaveLength(0);
    });

    it("shows why a delete failed and keeps the dialog open", async () => {
      mockFetch({
        ...signedIn(),
        "GET /categories": respond.json(200, [dairy]),
        "DELETE /categories/c-dairy": respond.problem(500, "http-error", {
          detail: "Something went wrong",
        }),
      });
      const { user } = renderRoute("/categories");

      await user.click(
        await screen.findByRole("button", { name: "Delete Dairy" }),
      );
      const confirm = within(await dialog("Delete Dairy?"));
      await user.click(
        confirm.getByRole("button", { name: "Delete category" }),
      );

      expect(
        await confirm.findByText("Couldn't delete this category"),
      ).toBeInTheDocument();
    });
  });
});
