import Badge from "../../../../ui/components/Badge/Badge";
import Button from "../../../../ui/components/Button/Button";
import type { CurrentUser } from "../../../auth/types";

interface RecoveryEmailCardProps {
  user: CurrentUser;
  onSet: () => unknown;
  onRemove: () => unknown;
  onResend: () => unknown;
  resending?: boolean;
  /** e.g. "Recovery email removed."; the region is always mounted, so it's announced */
  status?: string;
}

/** Your recovery email and whether it's confirmed, with add/change, remove and resend. */
export default function RecoveryEmailCard({
  user,
  onSet,
  onRemove,
  onResend,
  resending = false,
  status,
}: RecoveryEmailCardProps) {
  return (
    <div className="border-line bg-surface flex flex-col gap-3 rounded-xl border p-4">
      <p className="text-sm">
        If you lose access to your sign-in email, "Forgot password?" can send
        the reset link here instead, once it's confirmed.
      </p>
      {user.recoveryEmail ? (
        <div className="flex flex-wrap items-center gap-2">
          <span className="text-heading font-medium break-all">
            {user.recoveryEmail}
          </span>
          {user.recoveryEmailVerified ? (
            <Badge variant="success">Confirmed</Badge>
          ) : (
            <Badge variant="warning">Not confirmed</Badge>
          )}
        </div>
      ) : (
        <p className="text-heading text-sm font-medium">No recovery email.</p>
      )}
      {user.recoveryEmail && !user.recoveryEmailVerified && (
        <p className="text-sm">
          Follow the link we emailed to {user.recoveryEmail} to confirm it.
          Until then, password resets go to your sign-in email.
        </p>
      )}
      <div className="flex flex-wrap items-center gap-2">
        <Button variant="secondary" onClick={onSet}>
          {user.recoveryEmail ? "Change" : "Add recovery email"}
        </Button>
        {user.recoveryEmail && (
          <Button variant="secondary" onClick={onRemove}>
            Remove
          </Button>
        )}
        {user.recoveryEmail && !user.recoveryEmailVerified && (
          <Button variant="secondary" onClick={onResend} disabled={resending}>
            {resending ? "Sending…" : "Resend confirmation link"}
          </Button>
        )}
      </div>
      <p role="status" className="text-sm">
        {status}
      </p>
    </div>
  );
}
