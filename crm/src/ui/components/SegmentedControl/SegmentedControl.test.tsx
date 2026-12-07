import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import SegmentedControl from "./SegmentedControl";

const options = [
  { value: "all", label: "All" },
  { value: "active", label: "Active" },
  { value: "inactive", label: "Inactive" },
] as const;

describe("SegmentedControl", () => {
  it("is a group of radios named by its label, with the value checked", () => {
    render(
      <SegmentedControl
        label="Status"
        options={options}
        value="active"
        onChange={() => {}}
      />,
    );

    const group = screen.getByRole("group", { name: "Status" });
    expect(group).toBeInTheDocument();
    expect(screen.getByRole("radio", { name: "Active" })).toBeChecked();
    expect(screen.getByRole("radio", { name: "All" })).not.toBeChecked();
  });

  it("reports the option picked", async () => {
    const onChange = vi.fn();
    render(
      <SegmentedControl
        label="Status"
        options={options}
        value="all"
        onChange={onChange}
      />,
    );

    await userEvent.click(screen.getByRole("radio", { name: "Inactive" }));

    expect(onChange).toHaveBeenCalledWith("inactive");
  });
});
