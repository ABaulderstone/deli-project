import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { Link } from "react-router";
import AuthPageLayout from "../../features/auth/components/AuthPageLayout/AuthPageLayout";
import { authLinkClasses } from "../../features/auth/components/AuthPageLayout/auth-link-classes";
import ForgotPasswordForm from "../../features/auth/components/ForgotPasswordForm/ForgotPasswordForm";
import {
  FORGOT_PASSWORD_FIELDS,
  forgotPasswordFormDefaults,
  forgotPasswordFormSchema,
  type ForgotPasswordFormValues,
} from "../../features/auth/components/ForgotPasswordForm/schema";
import { useRequestPasswordReset } from "../../features/auth/hooks/auth-hooks";
import { applyServerErrors } from "../../lib/form-errors";
import Alert from "../../ui/components/Alert/Alert";

export default function ForgotPasswordPage() {
  const requestReset = useRequestPasswordReset();
  const methods = useForm<ForgotPasswordFormValues>({
    resolver: zodResolver(forgotPasswordFormSchema),
    defaultValues: forgotPasswordFormDefaults,
  });

  const onSubmit = (values: ForgotPasswordFormValues) =>
    requestReset.mutate(values, {
      onError: (error) =>
        applyServerErrors(methods.setError, error, FORGOT_PASSWORD_FIELDS),
    });

  return (
    <AuthPageLayout title="Reset your password">
      {requestReset.isSuccess ? (
        // the backend answers the same whether or not the account exists, so we do too
        <Alert variant="info">
          If an account exists for that email, we've sent a link to reset the
          password. It expires in 30 minutes.
        </Alert>
      ) : (
        <ForgotPasswordForm
          methods={methods}
          onSubmit={onSubmit}
          submitting={requestReset.isPending}
        />
      )}
      <p className="mt-4 text-center">
        <Link to="/login" className={authLinkClasses}>
          Back to sign in
        </Link>
      </p>
    </AuthPageLayout>
  );
}
