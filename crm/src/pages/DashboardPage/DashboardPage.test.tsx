import { screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { attention, dashboardSummary } from "../../test/dashboard-fixtures";
import { mockFetch, respond, signedIn } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";

describe("DashboardPage", () => {
  it("shows the catalogue counts with links to each section", async () => {
    mockFetch({
      ...signedIn(),
      "GET /dashboard/summary": respond.json(200, dashboardSummary()),
    });
    renderRoute("/");

    const products = await screen.findByRole("region", {
      name: "Active products",
    });
    expect(products).toHaveTextContent("2");
    expect(products).toHaveTextContent("1 inactive");
    expect(
      within(products).getByRole("link", { name: "View products" }),
    ).toHaveAttribute("href", "/products");
    const categories = screen.getByRole("region", {
      name: "Active categories",
    });
    expect(categories).toHaveTextContent("3");
    expect(categories).toHaveTextContent("None inactive");
  });

  it("shows how many enquiries are new, linking to them", async () => {
    mockFetch({
      ...signedIn(),
      "GET /dashboard/summary": respond.json(
        200,
        dashboardSummary({ newEnquiries: 3 }),
      ),
    });
    renderRoute("/");

    const enquiries = await screen.findByRole("region", {
      name: "New enquiries",
    });
    expect(enquiries).toHaveTextContent("3");
    expect(
      within(enquiries).getByRole("link", { name: "View enquiries" }),
    ).toHaveAttribute("href", "/enquiries");
  });

  it("says when there are no new enquiries", async () => {
    mockFetch({
      ...signedIn(),
      "GET /dashboard/summary": respond.json(200, dashboardSummary()),
    });
    renderRoute("/");

    expect(
      await screen.findByRole("region", { name: "New enquiries" }),
    ).toHaveTextContent("All caught up");
  });

  it("lists active products that need attention, linking to each", async () => {
    mockFetch({
      ...signedIn(),
      "GET /dashboard/summary": respond.json(
        200,
        dashboardSummary({
          withoutImage: {
            count: 1,
            products: [{ id: "p-anchovies", name: "Anchovies" }],
          },
          withoutDescription: attention(12),
        }),
      ),
    });
    renderRoute("/");

    const noImage = await screen.findByRole("region", { name: "No image" });
    expect(
      within(noImage).getByRole("link", { name: "Anchovies" }),
    ).toHaveAttribute("href", "/products/p-anchovies");
    const noDescription = screen.getByRole("region", {
      name: "No description",
    });
    expect(noDescription).toHaveTextContent("12 to check");
    expect(noDescription).toHaveTextContent("and 2 more");
    expect(
      screen.getByRole("region", { name: "Missing prices" }),
    ).toHaveTextContent("All set");
  });

  it("lists recently changed products, newest first, flagging inactive ones", async () => {
    mockFetch({
      ...signedIn(),
      "GET /dashboard/summary": respond.json(
        200,
        dashboardSummary({
          recentlyChanged: [
            {
              id: "p-olives",
              name: "Olives",
              active: false,
              updatedAt: "2026-12-07T11:00:00Z",
            },
            {
              id: "p-brie",
              name: "Brie",
              active: true,
              updatedAt: "2026-12-06T09:30:00Z",
            },
          ],
        }),
      ),
    });
    renderRoute("/");

    const rows = within(
      await screen.findByRole("list", { name: "Recently changed" }),
    ).getAllByRole("listitem");
    expect(rows).toHaveLength(2);
    expect(
      within(rows[0]).getByRole("link", { name: "Olives" }),
    ).toHaveAttribute("href", "/products/p-olives");
    expect(rows[0]).toHaveTextContent("Inactive");
    expect(rows[0].querySelector("time")).toHaveAttribute(
      "datetime",
      "2026-12-07T11:00:00Z",
    );
    expect(rows[1]).not.toHaveTextContent("Inactive");
  });

  it("offers to add the first product when the catalogue is empty", async () => {
    mockFetch({
      ...signedIn(),
      "GET /dashboard/summary": respond.json(
        200,
        dashboardSummary({
          products: { active: 0, inactive: 0 },
          recentlyChanged: [],
        }),
      ),
    });
    renderRoute("/");

    expect(await screen.findByText(/No products yet/)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Add product" })).toHaveAttribute(
      "href",
      "/products/new",
    );
    expect(
      screen.queryByRole("heading", { name: "Needs attention" }),
    ).not.toBeInTheDocument();
  });

  it("offers a retry when loading fails", async () => {
    mockFetch({
      ...signedIn(),
      "GET /dashboard/summary": [
        respond.problem(503, "http-error"),
        respond.problem(503, "http-error"), // the automatic retry
        respond.json(200, dashboardSummary()),
      ],
    });
    const { user } = renderRoute("/");

    expect(
      await screen.findByText("Couldn't load the dashboard"),
    ).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Try again" }));

    expect(
      await screen.findByRole("region", { name: "Active products" }),
    ).toBeInTheDocument();
  });
});
