import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import Badge from "./Badge";

describe("Badge", () => {
  it("renders its text, so meaning doesn't rely on colour", () => {
    render(<Badge variant="success">Active</Badge>);

    expect(screen.getByText("Active")).toBeInTheDocument();
  });
});
