import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { editor } from "../../../../test/mock-fetch";
import RecoveryEmailCard from "./RecoveryEmailCard";

const renderCard = (
  recoveryEmail: string | null,
  recoveryEmailVerified = false,
) => {
  const handlers = { onSet: vi.fn(), onRemove: vi.fn(), onResend: vi.fn() };
  render(
    <RecoveryEmailCard
      user={{ ...editor, recoveryEmail, recoveryEmailVerified }}
      {...handlers}
    />,
  );
  return handlers;
};

describe("RecoveryEmailCard", () => {
  it("offers to add one when there's none", async () => {
    const { onSet } = renderCard(null);

    expect(screen.getByText("No recovery email.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Remove" })).toBeNull();
    await userEvent.click(
      screen.getByRole("button", { name: "Add recovery email" }),
    );
    expect(onSet).toHaveBeenCalled();
  });

  it("explains an unconfirmed address and offers to resend the link", async () => {
    const { onResend } = renderCard("me@home.test");

    expect(screen.getByText("Not confirmed")).toBeInTheDocument();
    expect(screen.getByText(/Follow the link we emailed/)).toBeInTheDocument();
    await userEvent.click(
      screen.getByRole("button", { name: "Resend confirmation link" }),
    );
    expect(onResend).toHaveBeenCalled();
  });

  it("shows a confirmed address with change and remove only", async () => {
    const { onRemove } = renderCard("me@home.test", true);

    expect(screen.getByText("Confirmed")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Change" })).toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "Resend confirmation link" }),
    ).toBeNull();
    await userEvent.click(screen.getByRole("button", { name: "Remove" }));
    expect(onRemove).toHaveBeenCalled();
  });
});
