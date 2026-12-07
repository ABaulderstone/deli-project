import { act, screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { emitAuthEvent } from "../../lib/api/auth-events";
import { mockFetch, respond, signedIn } from "../../test/mock-fetch";
import {
  categoryResponse,
  productResponse,
  variantResponse,
  productPage,
} from "../../test/product-fixtures";
import { renderRoute } from "../../test/test-utils";

const cheese = categoryResponse();
const heading = (name: string) =>
  screen.findByRole("heading", { level: 1, name });
const variant = (n: number) =>
  screen.getByRole("group", { name: `Variant ${n}` });

async function openForm(routes: Parameters<typeof mockFetch>[0] = {}) {
  const api = mockFetch({
    ...signedIn(),
    "GET /categories": respond.json(200, [cheese]),
    ...routes,
  });
  const rendered = renderRoute("/products/new");
  await screen.findByLabelText("Name");
  return { api, ...rendered };
}

describe("NewProductPage", () => {
  it("creates a single-variant product and opens it, saying it was created", async () => {
    const created = productResponse({
      variants: [variantResponse({ price: "12.50", wholesalePrice: "7.00" })],
    });
    const { api, user, router } = await openForm({
      "POST /products": respond.json(201, created),
    });

    await user.type(screen.getByLabelText("Name"), "Brie");
    await user.selectOptions(screen.getByLabelText("Category"), "c-cheese");
    await user.type(screen.getByLabelText("Price"), "12.5");
    await user.type(screen.getByLabelText("Wholesale price"), "7");
    await user.click(screen.getByRole("button", { name: "Save product" }));

    expect(await heading("Brie")).toBeInTheDocument();
    expect(router.state.location.pathname).toBe("/products/p-brie");
    expect(screen.getByText("Product created")).toBeInTheDocument();
    // the detail view comes from the create response: no second request
    expect(api.to("GET /products/p-brie")).toHaveLength(0);

    const [post] = api.to("POST /products");
    expect(post.headers["X-XSRF-TOKEN"]).toBeTruthy();
    expect(post.body).toEqual({
      categoryId: "c-cheese",
      name: "Brie",
      variants: [{ label: "Standard", price: "12.50", wholesalePrice: "7.00" }],
    });
  });

  it("puts a server error on a variant row's field", async () => {
    const { user } = await openForm({
      "POST /products": respond.problem(400, "validation-error", {
        errors: {
          "variants[1].price": ["must be greater than or equal to 0.00"],
        },
      }),
    });
    await user.type(screen.getByLabelText("Name"), "Brie");
    await user.selectOptions(screen.getByLabelText("Category"), "c-cheese");
    await user.click(
      screen.getByRole("switch", { name: "Comes in more than one size" }),
    );
    await user.type(within(variant(1)).getByLabelText("Label"), "Small");
    await user.click(screen.getByRole("button", { name: "Add variant" }));
    await user.type(within(variant(2)).getByLabelText("Label"), "Large");

    await user.click(screen.getByRole("button", { name: "Save product" }));

    expect(
      await within(variant(2)).findByText(
        "must be greater than or equal to 0.00",
      ),
    ).toBeInTheDocument();
    expect(within(variant(2)).getByLabelText("Price")).toHaveAttribute(
      "aria-invalid",
      "true",
    );
  });

  it("shows a taken slug on the slug field", async () => {
    const { user } = await openForm({
      "POST /products": respond.problem(409, "conflict", {
        detail: "Slug 'brie' already exists",
      }),
    });
    await user.type(screen.getByLabelText("Name"), "Brie");
    await user.type(screen.getByLabelText("Slug"), "brie");
    await user.selectOptions(screen.getByLabelText("Category"), "c-cheese");

    await user.click(screen.getByRole("button", { name: "Save product" }));

    expect(
      await screen.findByText("Slug 'brie' already exists"),
    ).toBeInTheDocument();
    expect(screen.getByLabelText("Slug")).toHaveAttribute(
      "aria-invalid",
      "true",
    );
  });

  it("asks before leaving with unsaved changes", async () => {
    const { user, router } = await openForm({
      "GET /products": respond.json(200, productPage([])),
    });
    await user.type(screen.getByLabelText("Name"), "Brie");

    await user.click(screen.getByRole("button", { name: "Cancel" }));
    const prompt = await screen.findByRole("dialog", {
      name: "Discard changes?",
    });
    await user.click(
      within(prompt).getByRole("button", { name: "Keep editing" }),
    );
    expect(router.state.location.pathname).toBe("/products/new");
    expect(screen.getByLabelText("Name")).toHaveValue("Brie");

    await user.click(screen.getByRole("button", { name: "Cancel" }));
    await user.click(
      within(
        await screen.findByRole("dialog", { name: "Discard changes?" }),
      ).getByRole("button", { name: "Discard changes" }),
    );
    expect(await heading("Products")).toBeInTheDocument();
  });

  it("leaves without asking when nothing was changed", async () => {
    const { user } = await openForm({
      "GET /products": respond.json(200, productPage([])),
    });

    await user.click(screen.getByRole("button", { name: "Cancel" }));

    expect(await heading("Products")).toBeInTheDocument();
    expect(
      screen.queryByRole("dialog", { name: "Discard changes?" }),
    ).toBeNull();
  });

  it("goes to sign-in without the prompt when the session ends mid-edit", async () => {
    const { user, router } = await openForm();
    await user.type(screen.getByLabelText("Name"), "Brie");

    act(() => emitAuthEvent("session-ended"));

    expect(await heading("Sign in to Deli CRM")).toBeInTheDocument();
    expect(router.state.location.search).toBe("?next=%2Fproducts%2Fnew");
  });

  it("asks for a category first when there are none", async () => {
    mockFetch({ ...signedIn(), "GET /categories": respond.json(200, []) });
    renderRoute("/products/new");

    expect(await screen.findByText("Add a category first")).toBeInTheDocument();
    expect(
      screen.getByRole("link", { name: "Go to categories" }),
    ).toHaveAttribute("href", "/categories");
  });
});
