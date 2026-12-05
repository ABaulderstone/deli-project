import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import Select from "./Select";

describe("Select", () => {
  it("is labelled by its label and selects an option", async () => {
    const user = userEvent.setup();
    render(
      <Select label="Category" defaultValue="">
        <option value="">Choose a category</option>
        <option value="cheese">Cheese</option>
      </Select>,
    );

    await user.selectOptions(screen.getByLabelText("Category"), "Cheese");

    expect(screen.getByLabelText("Category")).toHaveValue("cheese");
  });

  it("is marked invalid and described by the error message", () => {
    render(
      <Select label="Category" error="Please choose a category">
        <option value="">Choose a category</option>
      </Select>,
    );

    const select = screen.getByLabelText("Category");
    expect(select).toHaveAttribute("aria-invalid", "true");
    expect(select).toHaveAccessibleDescription("Please choose a category");
  });
});
