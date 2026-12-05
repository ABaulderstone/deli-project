import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import IconButton from "./IconButton";
import { faPen } from "@fortawesome/free-solid-svg-icons";
import userEvent from "@testing-library/user-event";
import type { FormEvent } from "react";

describe("IconButton", () => {
  it("Is named by its label", () => {
    render(<IconButton icon={faPen} label="Edit Buy Milk" />);

    const btn = screen.getByRole("button", { name: "Edit Buy Milk" });
    expect(btn).toBeInTheDocument();
  });

  it("calls onClick when clicked", async () => {
    const user = userEvent.setup();
    const onClick = vi.fn();
    render(<IconButton icon={faPen} label="Edit Buy Milk" onClick={onClick} />);

    const btn = screen.getByRole("button", { name: "Edit Buy Milk" });
    await user.click(btn);
    expect(onClick).toHaveBeenCalledOnce();
  });

  it("does not call onClick when disabled and clicked", async () => {
    const user = userEvent.setup();
    const onClick = vi.fn();
    render(
      <IconButton
        icon={faPen}
        label="Edit Buy Milk"
        onClick={onClick}
        disabled
      />,
    );

    const btn = screen.getByRole("button", { name: "Edit Buy Milk" });
    await user.click(btn);
    expect(onClick).not.toHaveBeenCalled();
  });

  it("does not submit surrounding form by default", async () => {
    const user = userEvent.setup();
    const onSubmit = vi.fn((event: FormEvent) => event.preventDefault());
    render(
      <form onSubmit={onSubmit}>
        <IconButton icon={faPen} label="Edit Buy Milk" disabled />
      </form>,
    );
    const btn = screen.getByRole("button", { name: "Edit Buy Milk" });
    await user.click(btn);
    expect(onSubmit).not.toHaveBeenCalled();
  });
});
