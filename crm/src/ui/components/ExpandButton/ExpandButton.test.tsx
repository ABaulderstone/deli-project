import { describe, it, expect, vi } from "vitest";
import { render, screen } from "@testing-library/react";
import ExpandButton from "./ExpandButton";
import userEvent from "@testing-library/user-event";

describe("ExpandButton", () => {
  it("is named by its label and reports collapsed state", () => {
    render(
      <ExpandButton expanded={false} onClick={() => {}} label="Description" />,
    );

    const button = screen.getByRole("button", { name: "Description" });
    expect(button).toBeInTheDocument();
    expect(button).toHaveAttribute("aria-expanded", "false");
  });

  it("points aria-controls at the element it controls", () => {
    render(
      <ExpandButton
        expanded={false}
        onClick={() => {}}
        label="Description"
        controls="panel-1"
      />,
    );

    const button = screen.getByRole("button", { name: "Description" });

    expect(button).toHaveAttribute("aria-controls", "panel-1");
  });
  it("calls onClick when clicked", async () => {
    const user = userEvent.setup();
    const onClick = vi.fn();

    render(
      <ExpandButton
        expanded={false}
        onClick={onClick}
        label="Description"
        controls="panel-1"
      />,
    );
    const button = screen.getByRole("button", { name: "Description" });
    await user.click(button);

    expect(onClick).toHaveBeenCalledOnce();
  });
});
