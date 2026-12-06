import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import {
  useResendInvite,
  useResendRecoveryEmailConfirmation,
  useSendPasswordReset,
} from "../../hooks/user-hooks";
import type { User } from "../../types";

export type UserEmailKind = "invite" | "reset" | "recovery-confirmation";

interface SendUserEmailDialogProps {
  user: User;
  kind: UserEmailKind;
  onDone: () => unknown;
}

/**
 * Modal content: confirms, sends the invite again, a password-reset link or the recovery email's
 * confirmation link, then says it's sent.
 */
export default function SendUserEmailDialog({
  user,
  kind,
  onDone,
}: SendUserEmailDialogProps) {
  const sends = {
    invite: useResendInvite(),
    reset: useSendPasswordReset(),
    "recovery-confirmation": useResendRecoveryEmailConfirmation(),
  };
  const send = sends[kind];
  const to =
    kind === "recovery-confirmation" ? (user.recoveryEmail ?? "") : user.email;

  if (send.isSuccess) {
    const sent = {
      invite: "Invite sent to ",
      reset: "Reset link sent to ",
      "recovery-confirmation": "Confirmation link sent to ",
    }[kind];
    return (
      <div className="flex flex-col gap-4">
        <p role="status" className="text-sm">
          {sent}
          <strong className="text-heading">{to}</strong>.
        </p>
        <div className="flex justify-end">
          <Button data-autofocus onClick={onDone}>
            Close
          </Button>
        </div>
      </div>
    );
  }

  const name = <strong className="text-heading">{user.name}</strong>;
  return (
    <div className="flex flex-col gap-4">
      {send.isError && (
        <Alert variant="error" title="Couldn't send the email">
          {send.error.message}
        </Alert>
      )}
      <p className="text-sm">
        {kind === "invite" && (
          <>
            Send {name} a new invite at {to}? The link lasts 3 days.
          </>
        )}
        {kind === "reset" && (
          <>
            Email {name} a link to choose a new password, at {to}? It lasts 30
            minutes.
          </>
        )}
        {kind === "recovery-confirmation" && (
          <>
            Email a new link to confirm {name}&rsquo;s recovery email, {to}? It
            lasts 3 days. Until it&rsquo;s confirmed, password resets only go to
            their sign-in email.
          </>
        )}
      </p>
      <div className="flex justify-end gap-2">
        <Button variant="secondary" data-autofocus onClick={onDone}>
          Cancel
        </Button>
        <Button disabled={send.isPending} onClick={() => send.mutate(user.id)}>
          {send.isPending
            ? "Sending…"
            : {
                invite: "Send invite",
                reset: "Send reset link",
                "recovery-confirmation": "Send confirmation link",
              }[kind]}
        </Button>
      </div>
    </div>
  );
}
