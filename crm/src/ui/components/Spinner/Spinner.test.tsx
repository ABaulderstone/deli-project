import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import Spinner from "./Spinner";

describe("Spinner", () => {
  it("is a status named 'Loading' by default", () => {
    render(<Spinner />);

    expect(screen.getByRole("status")).toHaveTextContent("Loading");
  });

  it("uses a custom label when given", () => {
    render(<Spinner label="Loading categories" />);

    expect(screen.getByRole("status")).toHaveTextContent("Loading categories");
  });
});
