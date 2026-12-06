import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm } from "react-hook-form";
import QRCode from "react-qr-code";
import { Link, Navigate, useSearchParams } from "react-router";
import AuthPageLayout from "../../features/auth/components/AuthPageLayout/AuthPageLayout";
import { authLinkClasses } from "../../features/auth/components/AuthPageLayout/auth-link-classes";
import RecoveryCodes from "../../features/auth/components/RecoveryCodes/RecoveryCodes";
import TwoFactorCodeForm from "../../features/auth/components/TwoFactorCodeForm/TwoFactorCodeForm";
import {
  TWO_FACTOR_CODE_FIELDS,
  twoFactorCodeDefaults,
  twoFactorCodeSchema,
  type TwoFactorCodeValues,
} from "../../features/auth/components/TwoFactorCodeForm/schema";
import {
  useConfirmMfaSetup,
  useCurrentUser,
  useFinishSignIn,
  useMfaSetup,
} from "../../features/auth/hooks/auth-hooks";
import { safeNext } from "../../features/auth/utils/safe-next";
import { isSignInTimedOut } from "../../features/auth/utils/sign-in-errors";
import { applyServerErrors } from "../../lib/form-errors";
import Alert from "../../ui/components/Alert/Alert";
import Spinner from "../../ui/components/Spinner/Spinner";

/** "ABCD EFGH IJKL …": easier to read out and type in. */
const groupKey = (secret: string) => secret.match(/.{1,4}/g)?.join(" ") ?? "";

/**
 * The maintainer's first sign-in (POST /auth/login said MFA_SETUP_REQUIRED): scan a QR code,
 * confirm with a code, save the recovery codes, then continue signed in. The QR code is drawn
 * here, so the secret never goes to a third-party service.
 */
export default function TwoFactorSetupPage() {
  const [params] = useSearchParams();
  const next = safeNext(params.get("next"));
  const { data: user } = useCurrentUser();
  const setup = useMfaSetup();
  const confirm = useConfirmMfaSetup();
  const finishSignIn = useFinishSignIn();
  const [recoveryCodes, setRecoveryCodes] = useState<string[] | null>(null);
  const methods = useForm<TwoFactorCodeValues>({
    resolver: zodResolver(twoFactorCodeSchema("app")),
    defaultValues: twoFactorCodeDefaults,
  });

  if (user) return <Navigate to={next} replace />;

  const loginLink = `/login?next=${encodeURIComponent(next)}`;

  if (recoveryCodes) {
    return (
      <AuthPageLayout title="Save your recovery codes">
        <RecoveryCodes codes={recoveryCodes} onContinue={finishSignIn} />
      </AuthPageLayout>
    );
  }

  if (isSignInTimedOut(setup.error) || isSignInTimedOut(confirm.error)) {
    return (
      <AuthPageLayout title="Sign in again">
        <Alert variant="info">
          Your sign-in timed out. Enter your password again to restart
          two-factor setup.
        </Alert>
        <p className="mt-4 text-center">
          <Link to={loginLink} className={authLinkClasses}>
            Back to sign in
          </Link>
        </p>
      </AuthPageLayout>
    );
  }

  const onSubmit = ({ code }: TwoFactorCodeValues) =>
    confirm.mutate(code, {
      onSuccess: (response) => setRecoveryCodes(response.recoveryCodes),
      onError: (error) =>
        applyServerErrors(methods.setError, error, TWO_FACTOR_CODE_FIELDS),
    });

  return (
    <AuthPageLayout title="Set up two-factor sign-in">
      <p className="mb-4 text-sm">
        Your account needs a code from an authenticator app as well as your
        password.
      </p>
      {setup.isPending ? (
        <Spinner label="Preparing your QR code" />
      ) : setup.isError ? (
        <Alert variant="error" title="Couldn't start setup">
          {setup.error.message}
        </Alert>
      ) : (
        <ol className="flex list-decimal flex-col gap-4 pl-5 text-sm">
          <li>
            Install an authenticator app on your phone, such as Google
            Authenticator, Microsoft Authenticator or 1Password.
          </li>
          <li className="flex flex-col gap-2">
            <span>Scan this QR code with it:</span>
            <div className="self-start rounded-lg bg-white p-3">
              <QRCode
                value={setup.data.otpauthUri}
                size={168}
                role="img"
                aria-label="QR code for your authenticator app"
              />
            </div>
            <details>
              <summary className={`${authLinkClasses} cursor-pointer`}>
                Can't scan it?
              </summary>
              <p className="mt-2">
                Choose "enter a setup key" in the app, and type:
              </p>
              <p
                aria-label="Setup key"
                className="text-heading mt-1 font-mono break-all"
              >
                {groupKey(setup.data.secret)}
              </p>
            </details>
          </li>
          <li className="flex flex-col gap-2">
            <span>Enter the 6-digit code the app shows:</span>
            <TwoFactorCodeForm
              methods={methods}
              onSubmit={onSubmit}
              submitting={confirm.isPending}
              mode="app"
              submitLabel="Turn on two-factor sign-in"
              submittingLabel="Checking…"
            />
          </li>
        </ol>
      )}
      <p className="mt-4 text-center">
        <Link to={loginLink} className={authLinkClasses}>
          Back to sign in
        </Link>
      </p>
    </AuthPageLayout>
  );
}
