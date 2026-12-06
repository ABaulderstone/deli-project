import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { Link, useSearchParams } from "react-router";
import AuthPageLayout from "../../features/auth/components/AuthPageLayout/AuthPageLayout";
import { authLinkClasses } from "../../features/auth/components/AuthPageLayout/auth-link-classes";
import ResetPasswordForm from "../../features/auth/components/ResetPasswordForm/ResetPasswordForm";
import {
  RESET_PASSWORD_FIELDS,
  resetPasswordFormDefaults,
  resetPasswordFormSchema,
  type ResetPasswordFormValues,
} from "../../features/auth/components/ResetPasswordForm/schema";
import { useResetPassword } from "../../features/auth/hooks/auth-hooks";
import { ApiError } from "../../lib/api/api-error";
import { applyServerErrors, ROOT_SERVER_ERROR } from "../../lib/form-errors";
import Alert from "../../ui/components/Alert/Alert";

/**
 * Reached from the emailed link: /reset-password?token=… (backend app.frontend.reset-password-url).
 * An invite uses the same page with `&welcome=1`, worded as choosing a first password.
 */
export default function ResetPasswordPage() {
  const [params] = useSearchParams();
  const token = params.get("token");
  const welcome = params.get("welcome") === "1";
  const title = welcome
    ? "Welcome! Choose your password"
    : "Set a new password";
  const reset = useResetPassword();
  const methods = useForm<ResetPasswordFormValues>({
    resolver: zodResolver(resetPasswordFormSchema),
    defaultValues: resetPasswordFormDefaults,
  });

  const requestNewLink = (
    <Link to="/forgot-password" className={authLinkClasses}>
      Request a new link
    </Link>
  );

  if (!token) {
    return (
      <AuthPageLayout title={title}>
        <Alert variant="error">
          This reset link is incomplete. Use the link from your email, or
          request a new one.
        </Alert>
        <p className="mt-4 text-center">{requestNewLink}</p>
      </AuthPageLayout>
    );
  }

  const onSubmit = ({ newPassword }: ResetPasswordFormValues) =>
    reset.mutate(
      { token, newPassword },
      {
        onError: (error) => {
          if (error instanceof ApiError && error.type === "invalid-token") {
            methods.setError(ROOT_SERVER_ERROR, {
              type: "server",
              message: welcome
                ? "This invite link is invalid, has expired or was already used. Ask your admin to send a new invite."
                : "This reset link is invalid, has expired or was already used.",
            });
            return;
          }
          applyServerErrors(methods.setError, error, RESET_PASSWORD_FIELDS);
        },
      },
    );

  return (
    <AuthPageLayout title={title}>
      {reset.isSuccess ? (
        <>
          <Alert variant="info">
            {welcome
              ? "Your password is set. Sign in to get started."
              : "Your password has been changed, and you've been signed out everywhere. Sign in with your new password."}
          </Alert>
          <p className="mt-4 text-center">
            <Link to="/login" className={authLinkClasses}>
              Sign in
            </Link>
          </p>
        </>
      ) : (
        <ResetPasswordForm
          methods={methods}
          onSubmit={onSubmit}
          submitting={reset.isPending}
          serverErrorAction={requestNewLink}
        />
      )}
    </AuthPageLayout>
  );
}
