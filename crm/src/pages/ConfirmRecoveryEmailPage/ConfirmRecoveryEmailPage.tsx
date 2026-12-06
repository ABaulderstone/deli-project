import { Link, useSearchParams } from "react-router";
import AuthPageLayout from "../../features/auth/components/AuthPageLayout/AuthPageLayout";
import { authLinkClasses } from "../../features/auth/components/AuthPageLayout/auth-link-classes";
import { useConfirmRecoveryEmail } from "../../features/auth/hooks/auth-hooks";
import { ApiError } from "../../lib/api/api-error";
import Alert from "../../ui/components/Alert/Alert";
import Button from "../../ui/components/Button/Button";

const TITLE = "Confirm your recovery email";

/**
 * Reached from the emailed link: /confirm-recovery-email?token=… (backend
 * app.frontend.confirm-recovery-email-url). Public: whoever reads that mailbox may never sign in
 * here. Confirming takes a click rather than happening on load, so a mail scanner opening the link
 * (or StrictMode's double effects) can't use the token up.
 */
export default function ConfirmRecoveryEmailPage() {
  const [params] = useSearchParams();
  const token = params.get("token");
  const confirm = useConfirmRecoveryEmail();

  const signIn = (
    <p className="mt-4 text-center">
      <Link to="/login" className={authLinkClasses}>
        Go to sign in
      </Link>
    </p>
  );

  if (!token) {
    return (
      <AuthPageLayout title={TITLE}>
        <Alert variant="error">
          This confirmation link is incomplete. Use the link from your email.
        </Alert>
        {signIn}
      </AuthPageLayout>
    );
  }

  if (confirm.isSuccess) {
    return (
      <AuthPageLayout title={TITLE}>
        <Alert variant="info">
          Your recovery email is confirmed. If you ever lose access to your
          sign-in email, &ldquo;Forgot password?&rdquo; can send a reset link
          here.
        </Alert>
        {signIn}
      </AuthPageLayout>
    );
  }

  const expired =
    confirm.error instanceof ApiError && confirm.error.type === "invalid-token";
  return (
    <AuthPageLayout title={TITLE}>
      {confirm.isError && (
        <Alert variant="error">
          {expired
            ? "This link is invalid, has expired or was already used. Ask your admin to send a new one."
            : confirm.error.message}
        </Alert>
      )}
      <div className="flex flex-col gap-4">
        <p className="text-sm">
          This address was added as the recovery email for a Deli CRM account.
          Confirm it so password reset links can be sent here.
        </p>
        <Button
          disabled={confirm.isPending}
          onClick={() => confirm.mutate(token)}
        >
          {confirm.isPending ? "Confirming…" : "Confirm this address"}
        </Button>
      </div>
    </AuthPageLayout>
  );
}
