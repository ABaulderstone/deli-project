import { screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { mockFetch, respond, signedIn } from "../../test/mock-fetch";
import { productResponse, variantResponse } from "../../test/product-fixtures";
import { renderRoute } from "../../test/test-utils";

const list = () => screen.findByRole("list", { name: "Products" });

describe("ProductsPage", () => {
  it("lists products with their category, variant count and status", async () => {
    mockFetch({
      ...signedIn(),
      "GET /products": respond.json(200, [
        productResponse(),
        productResponse({
          id: "p-olives",
          name: "Kalamata olives",
          active: false,
          category: { id: "c-olives", name: "Olives", active: false },
          variants: [
            variantResponse({ id: "v1", label: "Small" }),
            variantResponse({ id: "v2", label: "Large" }),
          ],
        }),
      ]),
    });
    renderRoute("/products");

    const rows = within(await list()).getAllByRole("listitem");
    expect(rows).toHaveLength(2);
    expect(within(rows[0]).getByRole("link", { name: "Brie" })).toHaveAttribute(
      "href",
      "/products/p-brie",
    );
    expect(rows[0]).toHaveTextContent("Cheese · 1 variant");
    expect(rows[1]).toHaveTextContent(
      "Olives (inactive category) · 2 variants",
    );
    expect(rows[1]).toHaveTextContent("Inactive");
  });

  it("shows each product's image as a thumbnail, or a placeholder", async () => {
    const url = "http://127.0.0.1:10000/devstoreaccount1/product-images/a.jpg";
    mockFetch({
      ...signedIn(),
      "GET /products": respond.json(200, [
        productResponse({ image: { url, altText: "A wedge of brie" } }),
        productResponse({ id: "p-edam", name: "Edam" }),
      ]),
    });
    renderRoute("/products");

    const [brie, edam] = within(await list()).getAllByRole("listitem");
    // decorative: the name is the link beside it, so it isn't read twice
    const thumbnail = brie.querySelector("img");
    expect(thumbnail).toHaveAttribute("src", url);
    expect(thumbnail).toHaveAttribute("alt", "");
    expect(edam.querySelector("img")).toBeNull();
    expect(edam.querySelector("[aria-hidden='true']")).not.toBeNull();
  });

  it("links to the add-product page", async () => {
    mockFetch({ ...signedIn(), "GET /products": respond.json(200, []) });
    renderRoute("/products");

    expect(
      await screen.findByRole("link", { name: "Add product" }),
    ).toHaveAttribute("href", "/products/new");
  });

  it("has an empty state", async () => {
    mockFetch({ ...signedIn(), "GET /products": respond.json(200, []) });
    renderRoute("/products");

    expect(await screen.findByText(/No products yet/)).toBeInTheDocument();
  });

  it("offers a retry when loading fails", async () => {
    mockFetch({
      ...signedIn(),
      "GET /products": [
        respond.problem(503, "http-error"),
        respond.problem(503, "http-error"), // the automatic retry
        respond.json(200, [productResponse()]),
      ],
    });
    const { user } = renderRoute("/products");

    expect(
      await screen.findByText("Couldn't load products"),
    ).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Try again" }));

    expect(within(await list()).getAllByRole("listitem")).toHaveLength(1);
  });
});
