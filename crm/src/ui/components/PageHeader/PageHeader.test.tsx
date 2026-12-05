import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import PageHeader from "./PageHeader";
import Button from "../Button/Button";

describe("PageHeader", () => {
  it("renders the title as the page's level-1 heading", () => {
    render(<PageHeader title="Categories" />);

    expect(
      screen.getByRole("heading", { level: 1, name: "Categories" }),
    ).toBeInTheDocument();
  });

  it("renders the description and actions when given", () => {
    render(
      <PageHeader
        title="Categories"
        description="Group products for the storefront menu."
        actions={<Button>Add category</Button>}
      />,
    );

    expect(
      screen.getByText("Group products for the storefront menu."),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Add category" }),
    ).toBeInTheDocument();
  });
});
