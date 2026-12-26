import { zodResolver } from "@hookform/resolvers/zod";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useForm } from "react-hook-form";
import { describe, expect, it, vi } from "vitest";
import EnquiryReplyForm from "./EnquiryReplyForm";
import { enquiryReplySchema, type EnquiryReplyValues } from "./schema";

function Harness({
  onSubmit,
  submitting,
}: {
  onSubmit: (values: EnquiryReplyValues) => unknown;
  submitting?: boolean;
}) {
  const methods = useForm<EnquiryReplyValues>({
    resolver: zodResolver(enquiryReplySchema),
    defaultValues: { body: "" },
  });
  return (
    <EnquiryReplyForm
      methods={methods}
      onSubmit={onSubmit}
      customerName="Sam Taylor"
      submitting={submitting}
    />
  );
}

describe("EnquiryReplyForm", () => {
  it("counts the characters and sends the trimmed reply", async () => {
    const onSubmit = vi.fn();
    render(<Harness onSubmit={onSubmit} />);

    const field = screen.getByLabelText("Reply to Sam Taylor");
    await userEvent.type(field, " Hi Sam{Enter}Yes. ");
    expect(field).toHaveAccessibleDescription("11 of 4000 characters");
    await userEvent.click(screen.getByRole("button", { name: "Send reply" }));

    expect(onSubmit).toHaveBeenCalledWith(
      { body: "Hi Sam\nYes." },
      expect.anything(),
    );
  });

  it("won't send an empty reply", async () => {
    const onSubmit = vi.fn();
    render(<Harness onSubmit={onSubmit} />);

    await userEvent.click(screen.getByRole("button", { name: "Send reply" }));

    expect(await screen.findByText("Write your reply")).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("disables the button while sending", () => {
    render(<Harness onSubmit={vi.fn()} submitting />);
    expect(screen.getByRole("button", { name: "Sending…" })).toBeDisabled();
  });
});
