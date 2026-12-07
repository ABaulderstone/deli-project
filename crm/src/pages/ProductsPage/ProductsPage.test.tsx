import { screen, waitFor, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { mockFetch, respond, signedIn } from "../../test/mock-fetch";
import {
  categoryResponse,
  productPage,
  productResponse,
  variantResponse,
} from "../../test/product-fixtures";
import { renderRoute } from "../../test/test-utils";

const list = () => screen.findByRole("list", { name: "Products" });

describe("ProductsPage", () => {
  it("lists products with their category, variant count and status", async () => {
    mockFetch({
      ...signedIn(),
      "GET /products": respond.json(
        200,
        productPage([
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
      ),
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
      "GET /products": respond.json(
        200,
        productPage([
          productResponse({ image: { url, altText: "A wedge of brie" } }),
          productResponse({ id: "p-edam", name: "Edam" }),
        ]),
      ),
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
    mockFetch({
      ...signedIn(),
      "GET /products": respond.json(200, productPage([])),
    });
    renderRoute("/products");

    expect(
      await screen.findByRole("link", { name: "Add product" }),
    ).toHaveAttribute("href", "/products/new");
  });

  it("has an empty state", async () => {
    mockFetch({
      ...signedIn(),
      "GET /products": respond.json(200, productPage([])),
    });
    renderRoute("/products");

    expect(await screen.findByText(/No products yet/)).toBeInTheDocument();
  });

  it("offers a retry when loading fails", async () => {
    mockFetch({
      ...signedIn(),
      "GET /products": [
        respond.problem(503, "http-error"),
        respond.problem(503, "http-error"), // the automatic retry
        respond.json(200, productPage([productResponse()])),
      ],
    });
    const { user } = renderRoute("/products");

    expect(
      await screen.findByText("Couldn't load products"),
    ).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Try again" }));

    expect(within(await list()).getAllByRole("listitem")).toHaveLength(1);
  });

  describe("search, filters and pages", () => {
    const categories = [
      categoryResponse(),
      categoryResponse({ id: "c-olives", name: "Olives" }),
      categoryResponse({ id: "c-seasonal", name: "Seasonal", active: false }),
    ];
    const routes = (products = productPage([productResponse()])) => ({
      ...signedIn(),
      "GET /categories": respond.json(200, categories),
      "GET /products": respond.json(200, products),
    });
    const lastListQuery = (api: ReturnType<typeof mockFetch>) =>
      api.to("GET /products").at(-1)!.query;

    it("asks the API for what the URL says", async () => {
      const api = mockFetch(routes());
      renderRoute(
        "/products?q=brie&category=c-cheese&category=c-olives&status=inactive&page=2",
      );

      await list();
      const query = lastListQuery(api);
      expect(query.get("q")).toBe("brie");
      expect(query.getAll("categoryId")).toEqual(["c-cheese", "c-olives"]);
      expect(query.get("active")).toBe("false");
      expect(query.get("page")).toBe("2"); // pages count from 1 in the URL and the API
      expect(query.get("size")).toBe("20");
    });

    it("shows the URL's filters in the controls", async () => {
      mockFetch(routes());
      renderRoute("/products?q=brie&category=c-olives&status=active");

      expect(
        await screen.findByRole("searchbox", { name: "Search" }),
      ).toHaveValue("brie");
      // once the categories have loaded, the pick shows by name
      expect(
        await screen.findByRole("button", { name: "Categories Olives" }),
      ).toBeInTheDocument();
      expect(screen.getByRole("radio", { name: "Active" })).toBeChecked();
    });

    it("writes the search to the URL after a pause, back on page 1", async () => {
      const api = mockFetch(routes());
      const { router, user } = renderRoute("/products?page=3");
      await list();

      await user.type(
        screen.getByRole("searchbox", { name: "Search" }),
        " brie ",
      );

      await waitFor(() => expect(router.state.location.search).toBe("?q=brie"));
      await waitFor(() => expect(lastListQuery(api).get("q")).toBe("brie"));
      // typed, not navigated: the search replaced the history entry
      expect(router.state.historyAction).toBe("REPLACE");
    });

    it("searches straight away on Enter", async () => {
      mockFetch(routes());
      const { router, user } = renderRoute("/products");
      await list();

      await user.type(
        screen.getByRole("searchbox", { name: "Search" }),
        "olive{Enter}",
      );

      expect(router.state.location.search).toBe("?q=olive");
    });

    it("filters by several categories, labelling inactive ones", async () => {
      mockFetch(routes());
      const { router, user } = renderRoute("/products");
      await list();

      await user.click(screen.getByRole("button", { name: /^Categories/ }));
      await user.click(screen.getByRole("checkbox", { name: "Cheese" }));
      await user.click(
        screen.getByRole("checkbox", { name: "Seasonal (inactive)" }),
      );

      expect(router.state.location.search).toBe(
        "?category=c-cheese&category=c-seasonal",
      );
    });

    it("filters by status, and Clear filters goes back to everything", async () => {
      mockFetch(routes());
      const { router, user } = renderRoute("/products?q=brie&page=2");
      await list();

      await user.click(screen.getByRole("radio", { name: "Inactive" }));
      expect(router.state.location.search).toBe("?q=brie&status=inactive");

      await user.click(screen.getByRole("button", { name: "Clear filters" }));
      expect(router.state.location.search).toBe("");
      expect(screen.getByRole("searchbox", { name: "Search" })).toHaveValue("");
      expect(screen.getByRole("radio", { name: "All" })).toBeChecked();
    });

    it("pages through the results with links that keep the filters", async () => {
      mockFetch(
        routes(
          productPage([productResponse()], {
            page: 2,
            totalElements: 45,
            totalPages: 3,
            previousPage: 1,
            nextPage: 3,
          }),
        ),
      );
      renderRoute("/products?status=active&page=2");

      await list();
      expect(screen.getByRole("status")).toHaveTextContent(
        "Showing 21–40 of 45 products",
      );
      const pages = screen.getByRole("navigation", { name: "Product pages" });
      expect(
        within(pages).getByRole("link", { name: "Previous" }),
      ).toHaveAttribute("href", "/products?status=active");
      expect(within(pages).getByRole("link", { name: "Next" })).toHaveAttribute(
        "href",
        "/products?status=active&page=3",
      );
    });

    it("moves to the last page when the URL's page is past the end", async () => {
      mockFetch(
        routes(
          productPage([], {
            page: 9,
            totalElements: 21,
            totalPages: 2,
            previousPage: 2,
          }),
        ),
      );
      const { router } = renderRoute("/products?q=b&page=9");

      await waitFor(() =>
        expect(router.state.location.search).toBe("?q=b&page=2"),
      );
    });

    it("tells no matches apart from an empty catalogue", async () => {
      mockFetch(routes(productPage([])));
      const { user } = renderRoute("/products?q=zzz");

      expect(
        await screen.findByText(/No products match these filters/),
      ).toBeInTheDocument();
      expect(screen.getByText("No products match")).toHaveAttribute(
        "role",
        "status",
      );
      expect(screen.queryByText(/No products yet/)).not.toBeInTheDocument();

      const buttons = screen.getAllByRole("button", { name: "Clear filters" });
      await user.click(buttons[buttons.length - 1]);
      expect(await screen.findByText(/No products yet/)).toBeInTheDocument();
    });
  });
});
