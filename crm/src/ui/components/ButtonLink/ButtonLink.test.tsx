import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import ButtonLink from "./ButtonLink";

describe("ButtonLink", () => {
  it("is a link to its destination, not a button", () => {
    render(
      <MemoryRouter>
        <ButtonLink to="/products/new">Add product</ButtonLink>
      </MemoryRouter>,
    );

    expect(screen.getByRole("link", { name: "Add product" })).toHaveAttribute(
      "href",
      "/products/new",
    );
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });
});
