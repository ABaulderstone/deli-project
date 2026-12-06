import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { Link, Navigate, useSearchParams } from "react-router";
import AuthPageLayout from "../../features/auth/components/AuthPageLayout/AuthPageLayout";
import { authLinkClasses } from "../../features/auth/components/AuthPageLayout/auth-link-classes";
import TwoFactorCodeForm from "../../features/auth/components/TwoFactorCodeForm/TwoFactorCodeForm";
import {
  TWO_FACTOR_CODE_FIELDS,
  twoFactorCodeDefaults,
  twoFactorCodeSchema,
  type TwoFactorCodeMode,
  type TwoFactorCodeValues,
} from "../../features/auth/components/TwoFactorCodeForm/schema";
import {
  useCurrentUser,
  useVerifyMfa,
} from "../../features/auth/hooks/auth-hooks";
import { safeNext } from "../../features/auth/utils/safe-next";
import { isSignInTimedOut } from "../../features/auth/utils/sign-in-errors";
import { applyServerErrors } from "../../lib/form-errors";
import Alert from "../../ui/components/Alert/Alert";

/**
 * The maintainer's second sign-in step, after the password (POST /auth/login said
 * MFA_REQUIRED). A code from the authenticator app, or a recovery code.
 */
export default function TwoFactorPage() {
  const [params] = useSearchParams();
  const next = safeNext(params.get("next"));
  const { data: user } = useCurrentUser();
  const verify = useVerifyMfa();
  const [mode, setMode] = useState<TwoFactorCodeMode>("app");
  const methods = useForm<TwoFactorCodeValues>({
    resolver: zodResolver(twoFactorCodeSchema(mode)),
    defaultValues: twoFactorCodeDefaults,
  });

  // signed in (useVerifyMfa refetches the current user)
  if (user) return <Navigate to={next} replace />;

  const loginLink = `/login?next=${encodeURIComponent(next)}`;

  if (isSignInTimedOut(verify.error)) {
    return (
      <AuthPageLayout title="Sign in again">
        <Alert variant="info">
          Your sign-in timed out. Enter your password again to get a new chance
          to enter a code.
        </Alert>
        <p className="mt-4 text-center">
          <Link to={loginLink} className={authLinkClasses}>
            Back to sign in
          </Link>
        </p>
      </AuthPageLayout>
    );
  }

  const switchMode = () => {
    setMode(mode === "app" ? "recovery" : "app");
    methods.reset(twoFactorCodeDefaults);
  };

  const onSubmit = ({ code }: TwoFactorCodeValues) =>
    verify.mutate(code, {
      onError: (error) =>
        applyServerErrors(methods.setError, error, TWO_FACTOR_CODE_FIELDS),
    });

  return (
    <AuthPageLayout title="Enter your code">
      <p className="mb-4 text-sm">
        {mode === "app"
          ? "Open your authenticator app and enter the 6-digit code for Deli CRM."
          : "Enter one of the recovery codes you saved when you set up two-factor sign-in. Each one works once."}
      </p>
      <TwoFactorCodeForm
        methods={methods}
        onSubmit={onSubmit}
        submitting={verify.isPending}
        mode={mode}
        submitLabel="Verify"
        submittingLabel="Verifying…"
      />
      <p className="mt-4 flex flex-col items-center gap-2 text-center">
        <button type="button" onClick={switchMode} className={authLinkClasses}>
          {mode === "app"
            ? "Use a recovery code instead"
            : "Use a code from your app instead"}
        </button>
        <Link to={loginLink} className={authLinkClasses}>
          Back to sign in
        </Link>
      </p>
    </AuthPageLayout>
  );
}
