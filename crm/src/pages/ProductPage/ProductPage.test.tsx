import { screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { mockFetch, respond, signedIn } from "../../test/mock-fetch";
import { productResponse, variantResponse } from "../../test/product-fixtures";
import { renderRoute } from "../../test/test-utils";

describe("ProductPage", () => {
  it("shows the product and its variants, with sizes, prices and margin", async () => {
    mockFetch({
      ...signedIn(),
      "GET /products/p-brie": respond.json(
        200,
        productResponse({
          description: "Soft cow's milk cheese.",
          category: { id: "c-cheese", name: "Cheese", active: false },
          variants: [
            variantResponse({
              id: "v1",
              label: "200 g",
              unitSize: "200.00",
              unitSizeUom: "G",
              price: "10.00",
              wholesalePrice: "6.00",
            }),
            variantResponse({ id: "v2", label: "Whole wheel" }),
          ],
        }),
      ),
    });
    renderRoute("/products/p-brie");

    expect(
      await screen.findByRole("heading", { level: 1, name: "Brie" }),
    ).toBeInTheDocument();
    expect(screen.getByText("Soft cow's milk cheese.")).toBeInTheDocument();
    expect(screen.getByText("Inactive category")).toBeInTheDocument();
    // no "created" message unless we just came from the form
    expect(screen.queryByText("Product created")).not.toBeInTheDocument();

    const rows = within(screen.getByRole("table")).getAllByRole("row");
    expect(rows[1]).toHaveTextContent("200 g200 g10.006.0040%");
    // missing values show as a dash
    expect(rows[2]).toHaveTextContent("Whole wheel————");
  });

  it("says when the product doesn't exist", async () => {
    mockFetch({
      ...signedIn(),
      "GET /products/missing": respond.problem(404, "not-found"),
    });
    renderRoute("/products/missing");

    expect(
      await screen.findByRole("heading", {
        level: 1,
        name: "Product not found",
      }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("link", { name: "Back to products" }),
    ).toHaveAttribute("href", "/products");
  });
});
