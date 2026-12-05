import { zodResolver } from "@hookform/resolvers/zod";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useForm } from "react-hook-form";
import { describe, expect, it, vi } from "vitest";
import ForgotPasswordForm from "./ForgotPasswordForm";
import {
  forgotPasswordFormDefaults,
  forgotPasswordFormSchema,
  type ForgotPasswordFormValues,
} from "./schema";

function FormWrapper({
  onSubmit,
}: {
  onSubmit: (values: ForgotPasswordFormValues) => unknown;
}) {
  const methods = useForm<ForgotPasswordFormValues>({
    resolver: zodResolver(forgotPasswordFormSchema),
    defaultValues: forgotPasswordFormDefaults,
  });
  return <ForgotPasswordForm methods={methods} onSubmit={onSubmit} />;
}

function renderForm() {
  const onSubmit = vi.fn();
  render(<FormWrapper onSubmit={onSubmit} />);
  return { onSubmit, user: userEvent.setup() };
}

describe("ForgotPasswordForm", () => {
  it("requires a valid email", async () => {
    const { user, onSubmit } = renderForm();

    await user.click(screen.getByRole("button", { name: "Send reset link" }));

    expect(await screen.findByText("Email is required")).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("submits to the main email by default", async () => {
    const { user, onSubmit } = renderForm();

    await user.type(screen.getByLabelText("Email"), "editor@deli.dev");
    await user.click(screen.getByRole("button", { name: "Send reset link" }));

    expect(onSubmit.mock.calls[0][0]).toEqual({
      email: "editor@deli.dev",
      useRecoveryEmail: false,
    });
  });

  it("can send the link to the recovery email instead", async () => {
    const { user, onSubmit } = renderForm();

    await user.type(screen.getByLabelText("Email"), "editor@deli.dev");
    await user.click(
      screen.getByRole("switch", {
        name: "Send it to my recovery email instead",
      }),
    );
    await user.click(screen.getByRole("button", { name: "Send reset link" }));

    expect(onSubmit.mock.calls[0][0]).toEqual({
      email: "editor@deli.dev",
      useRecoveryEmail: true,
    });
  });
});
