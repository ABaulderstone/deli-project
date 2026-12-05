import { zodResolver } from "@hookform/resolvers/zod";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useEffect } from "react";
import { useForm } from "react-hook-form";
import { describe, expect, it, vi } from "vitest";
import LoginForm from "./LoginForm";
import {
  loginFormDefaults,
  loginFormSchema,
  type LoginFormValues,
} from "./schema";

function FormWrapper({
  onSubmit,
  submitting,
  serverError,
}: {
  onSubmit: (values: LoginFormValues) => unknown;
  submitting?: boolean;
  serverError?: string;
}) {
  const methods = useForm<LoginFormValues>({
    resolver: zodResolver(loginFormSchema),
    defaultValues: loginFormDefaults,
  });
  const { setError } = methods;
  useEffect(() => {
    if (serverError) setError("root.server", { message: serverError });
  }, [serverError, setError]);
  return (
    <LoginForm methods={methods} onSubmit={onSubmit} submitting={submitting} />
  );
}

function renderForm(
  props: { submitting?: boolean; serverError?: string } = {},
) {
  const onSubmit = vi.fn();
  render(<FormWrapper onSubmit={onSubmit} {...props} />);
  return { onSubmit, user: userEvent.setup() };
}

describe("LoginForm", () => {
  it("requires email and password", async () => {
    const { user, onSubmit } = renderForm();

    await user.click(screen.getByRole("button", { name: "Sign in" }));

    expect(await screen.findByText("Email is required")).toBeInTheDocument();
    expect(screen.getByText("Password is required")).toBeInTheDocument();
    expect(screen.getByLabelText("Email")).toHaveAttribute(
      "aria-invalid",
      "true",
    );
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("rejects a malformed email", async () => {
    const { user, onSubmit } = renderForm();

    await user.type(screen.getByLabelText("Email"), "not-an-email");
    await user.type(screen.getByLabelText("Password"), "secret");
    await user.click(screen.getByRole("button", { name: "Sign in" }));

    expect(
      await screen.findByText("Enter a valid email address"),
    ).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("submits the trimmed email and the password", async () => {
    const { user, onSubmit } = renderForm();

    await user.type(screen.getByLabelText("Email"), "  editor@deli.dev ");
    await user.type(screen.getByLabelText("Password"), " pass word ");
    await user.click(screen.getByRole("button", { name: "Sign in" }));

    expect(onSubmit).toHaveBeenCalledOnce();
    // passwords are never trimmed: spaces can be part of them
    expect(onSubmit.mock.calls[0][0]).toEqual({
      email: "editor@deli.dev",
      password: " pass word ",
    });
  });

  it("uses autocomplete hints so password managers fill it", () => {
    renderForm();

    expect(screen.getByLabelText("Email")).toHaveAttribute(
      "autocomplete",
      "username",
    );
    expect(screen.getByLabelText("Password")).toHaveAttribute(
      "autocomplete",
      "current-password",
    );
  });

  it("shows a server error above the fields", async () => {
    renderForm({ serverError: "Invalid email or password" });

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Invalid email or password",
    );
  });

  it("disables the button while submitting", () => {
    renderForm({ submitting: true });

    expect(screen.getByRole("button", { name: "Signing in…" })).toBeDisabled();
  });
});
