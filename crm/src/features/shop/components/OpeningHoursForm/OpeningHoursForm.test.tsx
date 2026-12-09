import { zodResolver } from "@hookform/resolvers/zod";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useForm } from "react-hook-form";
import { describe, expect, it, vi } from "vitest";
import { toOpeningHoursValues } from "../../api/opening-hours-mappers";
import OpeningHoursForm from "./OpeningHoursForm";
import { openingHoursSchema, type OpeningHoursValues } from "./schema";

const defaults = toOpeningHoursValues({
  days: [
    { day: "MONDAY", opens: "08:00", closes: "18:00" },
    { day: "TUESDAY", opens: "08:00", closes: "18:00" },
    { day: "WEDNESDAY", opens: "08:00", closes: "18:00" },
    { day: "THURSDAY", opens: "08:00", closes: "18:00" },
    { day: "FRIDAY", opens: "08:00", closes: "18:00" },
    { day: "SATURDAY", opens: "08:00", closes: "17:00" },
    { day: "SUNDAY", opens: null, closes: null },
  ],
});

function FormWrapper({
  onSubmit,
}: {
  onSubmit: (values: OpeningHoursValues) => unknown;
}) {
  const methods = useForm<OpeningHoursValues>({
    resolver: zodResolver(openingHoursSchema),
    defaultValues: defaults,
  });
  return (
    <OpeningHoursForm
      methods={methods}
      onSubmit={onSubmit}
      onReset={() => methods.reset(defaults)}
    />
  );
}

const day = (name: string) => screen.getByRole("group", { name });

describe("OpeningHoursForm", () => {
  it("shows a row per day: times when open, 'Closed' when not", () => {
    render(<FormWrapper onSubmit={vi.fn()} />);

    expect(screen.getAllByRole("group")).toHaveLength(7);
    expect(within(day("Monday")).getByLabelText("Opens")).toHaveValue("08:00");
    expect(within(day("Monday")).getByRole("switch")).toBeChecked();
    expect(within(day("Sunday")).getByText("Closed")).toBeInTheDocument();
    expect(within(day("Sunday")).queryByLabelText("Opens")).toBeNull();
  });

  it("keeps a day's times while it's switched off, and submits it closed", async () => {
    const onSubmit = vi.fn();
    const user = userEvent.setup();
    render(<FormWrapper onSubmit={onSubmit} />);

    await user.click(within(day("Saturday")).getByRole("switch"));
    expect(within(day("Saturday")).getByText("Closed")).toBeInTheDocument();
    await user.click(within(day("Saturday")).getByRole("switch"));
    expect(within(day("Saturday")).getByLabelText("Closes")).toHaveValue(
      "17:00",
    );

    await user.click(within(day("Monday")).getByRole("switch"));
    await user.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit.mock.calls[0][0].days[0]).toMatchObject({
      day: "MONDAY",
      open: false,
    });
  });

  it("marks a closing time before the opening time invalid, described by the message", async () => {
    const onSubmit = vi.fn();
    const user = userEvent.setup();
    render(<FormWrapper onSubmit={onSubmit} />);

    const closes = within(day("Tuesday")).getByLabelText("Closes");
    await user.clear(closes);
    await user.type(closes, "07:00");
    await user.click(screen.getByRole("button", { name: "Save" }));

    expect(closes).toHaveAttribute("aria-invalid", "true");
    expect(closes).toHaveAccessibleDescription(
      "Closing time must be after the opening time",
    );
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("enables Save and Undo only after a change, and Undo restores the week", async () => {
    const user = userEvent.setup();
    render(<FormWrapper onSubmit={vi.fn()} />);
    const save = screen.getByRole("button", { name: "Save" });
    const undo = screen.getByRole("button", { name: "Undo changes" });
    expect(save).toBeDisabled();
    expect(undo).toBeDisabled();

    await user.click(within(day("Sunday")).getByRole("switch"));
    expect(save).toBeEnabled();
    await user.click(undo);

    expect(within(day("Sunday")).getByText("Closed")).toBeInTheDocument();
    expect(save).toBeDisabled();
  });
});
