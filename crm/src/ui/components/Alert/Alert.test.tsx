import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import Alert from "./Alert";

describe("Alert", () => {
  it("announces errors assertively (role=alert) with a screen-reader prefix", () => {
    render(<Alert variant="error">Failed to load categories</Alert>);

    expect(screen.getByRole("alert")).toHaveTextContent(
      "Error: Failed to load categories",
    );
  });

  it.each([
    ["warning", "Warning: "],
    ["info", "Info: "],
  ] as const)("announces %s politely (role=status)", (variant, prefix) => {
    render(<Alert variant={variant}>No categories yet</Alert>);

    expect(screen.getByRole("status")).toHaveTextContent(
      `${prefix}No categories yet`,
    );
  });

  it("renders an optional title", () => {
    render(
      <Alert variant="error" title="Failed to load categories">
        Check your connection
      </Alert>,
    );

    expect(screen.getByText("Failed to load categories")).toBeInTheDocument();
    expect(screen.getByText("Check your connection")).toBeInTheDocument();
  });
});
