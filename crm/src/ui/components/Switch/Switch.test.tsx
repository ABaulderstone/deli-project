import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import Switch from "./Switch";

describe("Switch", () => {
  it("is a switch named by its label, reporting its state", () => {
    render(<Switch label="Active" checked onChange={() => {}} />);

    expect(screen.getByRole("switch", { name: "Active" })).toBeChecked();
  });

  it("calls onChange with the next state when toggled", async () => {
    const user = userEvent.setup();
    const onChange = vi.fn();
    render(<Switch label="Active" checked={false} onChange={onChange} />);

    await user.click(screen.getByRole("switch", { name: "Active" }));

    expect(onChange).toHaveBeenCalledExactlyOnceWith(true);
  });

  it("does not call onChange when disabled", async () => {
    const user = userEvent.setup();
    const onChange = vi.fn();
    render(
      <Switch label="Active" checked={false} onChange={onChange} disabled />,
    );

    await user.click(screen.getByRole("switch", { name: "Active" }));

    expect(onChange).not.toHaveBeenCalled();
  });
});
