import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import Input from "./Input";

describe("Input", () => {
  it("is labelled by its label", () => {
    render(<Input label="Name" />);

    expect(screen.getByLabelText("Name")).toBeInTheDocument();
  });

  it("is not marked invalid without an error", () => {
    render(<Input label="Name" />);

    const input = screen.getByLabelText("Name");
    expect(input).not.toHaveAttribute("aria-invalid");
    expect(input).not.toHaveAttribute("aria-describedby");
  });

  it("is marked invalid and described by the error message", () => {
    render(<Input label="Name" error="Name is required" />);

    const input = screen.getByLabelText("Name");
    expect(input).toHaveAttribute("aria-invalid", "true");
    expect(input).toHaveAccessibleDescription("Name is required");
  });

  it("gives each instance its own id, so labels never cross-wire", () => {
    render(
      <>
        <Input label="Name" />
        <Input label="Slug" />
      </>,
    );

    expect(screen.getByLabelText("Name").id).not.toBe(
      screen.getByLabelText("Slug").id,
    );
  });

  it("is described by its hint, and by both hint and error when invalid", () => {
    render(
      <Input
        label="Slug"
        hint="Generated from the name"
        error="Already taken"
      />,
    );

    expect(screen.getByLabelText("Slug")).toHaveAccessibleDescription(
      "Generated from the name Already taken",
    );
  });
});
