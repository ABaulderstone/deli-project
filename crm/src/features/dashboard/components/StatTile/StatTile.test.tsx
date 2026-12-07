import { render, screen, within } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import StatTile from "./StatTile";

describe("StatTile", () => {
  it("shows the number and detail in a region named by its label", () => {
    render(
      <MemoryRouter>
        <StatTile
          label="Active products"
          value={12}
          detail="3 inactive"
          to="/products"
          linkLabel="View products"
        />
      </MemoryRouter>,
    );

    const tile = screen.getByRole("region", { name: "Active products" });
    expect(tile).toHaveTextContent("12");
    expect(tile).toHaveTextContent("3 inactive");
    expect(
      within(tile).getByRole("link", { name: "View products" }),
    ).toHaveAttribute("href", "/products");
  });

  it("has no link without a destination", () => {
    render(<StatTile label="Active products" value={0} />);

    expect(screen.queryByRole("link")).not.toBeInTheDocument();
  });
});
