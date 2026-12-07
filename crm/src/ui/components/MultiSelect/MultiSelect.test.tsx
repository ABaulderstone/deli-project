import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { describe, expect, it, vi } from "vitest";
import MultiSelect from "./MultiSelect";

const options = [
  { value: "c1", label: "Cheese" },
  { value: "c2", label: "Olives" },
  { value: "c3", label: "Seasonal", hint: "inactive" },
];

function Controlled({
  initial = [],
  onChange = () => {},
}: {
  initial?: string[];
  onChange?: (selected: string[]) => void;
}) {
  const [selected, setSelected] = useState(initial);
  return (
    <>
      <MultiSelect
        label="Categories"
        options={options}
        selected={selected}
        onChange={(next) => {
          setSelected(next);
          onChange(next);
        }}
        placeholder="All categories"
        summary={(n) => `${n} categories`}
      />
      <button type="button">Elsewhere</button>
    </>
  );
}

const trigger = () => screen.getByRole("button", { name: /^Categories/ });

describe("MultiSelect", () => {
  it("names its button by the label and the current choice", () => {
    render(<Controlled />);

    expect(trigger()).toHaveAccessibleName("Categories All categories");
    expect(trigger()).toHaveAttribute("aria-expanded", "false");
  });

  it("opens a group of checkboxes and reports each pick in order", async () => {
    const onChange = vi.fn();
    render(<Controlled onChange={onChange} />);

    await userEvent.click(trigger());
    expect(trigger()).toHaveAttribute("aria-expanded", "true");
    expect(screen.getByRole("group", { name: "Categories" })).toBeVisible();
    await userEvent.click(screen.getByRole("checkbox", { name: "Olives" }));
    await userEvent.click(
      screen.getByRole("checkbox", { name: "Seasonal (inactive)" }),
    );

    expect(onChange).toHaveBeenLastCalledWith(["c2", "c3"]);
    expect(trigger()).toHaveAccessibleName("Categories 2 categories");
  });

  it("shows a single pick by name, and unticking removes it", async () => {
    const onChange = vi.fn();
    render(<Controlled initial={["c1"]} onChange={onChange} />);
    expect(trigger()).toHaveAccessibleName("Categories Cheese");

    await userEvent.click(trigger());
    await userEvent.click(screen.getByRole("checkbox", { name: "Cheese" }));

    expect(onChange).toHaveBeenLastCalledWith([]);
  });

  it("clears every pick", async () => {
    const onChange = vi.fn();
    render(<Controlled initial={["c1", "c2"]} onChange={onChange} />);

    await userEvent.click(trigger());
    await userEvent.click(
      screen.getByRole("button", { name: "Clear selection" }),
    );

    expect(onChange).toHaveBeenLastCalledWith([]);
  });

  it("closes on Escape and gives focus back to the button", async () => {
    render(<Controlled />);

    await userEvent.click(trigger());
    await userEvent.click(screen.getByRole("checkbox", { name: "Cheese" }));
    await userEvent.keyboard("{Escape}");

    expect(screen.queryByRole("group")).not.toBeInTheDocument();
    expect(trigger()).toHaveFocus();
  });

  it("closes on a click outside", async () => {
    render(<Controlled />);

    await userEvent.click(trigger());
    await userEvent.click(screen.getByRole("button", { name: "Elsewhere" }));

    expect(screen.queryByRole("group")).not.toBeInTheDocument();
  });
});
