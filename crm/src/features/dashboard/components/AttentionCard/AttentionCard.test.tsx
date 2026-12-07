import { render, screen, within } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import { attention } from "../../../../test/dashboard-fixtures";
import AttentionCard from "./AttentionCard";

const renderCard = (count: number) =>
  render(
    <MemoryRouter>
      <AttentionCard
        title="No image"
        allClearText="Every active product has an image."
        attention={attention(count)}
      />
    </MemoryRouter>,
  );

describe("AttentionCard", () => {
  it("is a region named by its title", () => {
    renderCard(0);

    expect(
      screen.getByRole("region", { name: "No image" }),
    ).toBeInTheDocument();
  });

  it("says all is well when nothing has the gap", () => {
    renderCard(0);

    expect(screen.getByText("All set")).toBeInTheDocument();
    expect(
      screen.getByText("Every active product has an image."),
    ).toBeInTheDocument();
    expect(screen.queryByRole("list")).not.toBeInTheDocument();
  });

  it("lists each product as a link to its page, with the count", () => {
    renderCard(2);

    expect(screen.getByText("2 to check")).toBeInTheDocument();
    const links = within(
      screen.getByRole("list", { name: "No image" }),
    ).getAllByRole("link");
    expect(links.map((link) => link.textContent)).toEqual([
      "Product 1",
      "Product 2",
    ]);
    expect(links[0]).toHaveAttribute("href", "/products/p-1");
    expect(screen.queryByText(/more/)).not.toBeInTheDocument();
  });

  it("says how many more there are than it names", () => {
    renderCard(13);

    expect(screen.getByText("13 to check")).toBeInTheDocument();
    expect(screen.getAllByRole("listitem")).toHaveLength(10);
    expect(screen.getByText(/and 3 more/)).toBeInTheDocument();
    expect(
      screen.getByRole("link", { name: "See all products" }),
    ).toHaveAttribute("href", "/products");
  });
});
