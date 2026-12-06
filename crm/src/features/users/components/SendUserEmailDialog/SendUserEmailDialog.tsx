import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import { useResendInvite, useSendPasswordReset } from "../../hooks/user-hooks";
import type { User } from "../../types";

interface SendUserEmailDialogProps {
  user: User;
  kind: "invite" | "reset";
  onDone: () => unknown;
}

/** Modal content: confirms, sends the invite again or a password-reset link, then says it's sent. */
export default function SendUserEmailDialog({
  user,
  kind,
  onDone,
}: SendUserEmailDialogProps) {
  const resend = useResendInvite();
  const reset = useSendPasswordReset();
  const send = kind === "invite" ? resend : reset;

  if (send.isSuccess) {
    return (
      <div className="flex flex-col gap-4">
        <p role="status" className="text-sm">
          {kind === "invite" ? "Invite sent to " : "Reset link sent to "}
          <strong className="text-heading">{user.email}</strong>.
        </p>
        <div className="flex justify-end">
          <Button data-autofocus onClick={onDone}>
            Close
          </Button>
        </div>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-4">
      {send.isError && (
        <Alert variant="error" title="Couldn't send the email">
          {send.error.message}
        </Alert>
      )}
      <p className="text-sm">
        {kind === "invite" ? (
          <>
            Send <strong className="text-heading">{user.name}</strong> a new
            invite at {user.email}? The link lasts 3 days.
          </>
        ) : (
          <>
            Email <strong className="text-heading">{user.name}</strong> a link
            to choose a new password, at {user.email}? It lasts 30 minutes.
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
            : kind === "invite"
              ? "Send invite"
              : "Send reset link"}
        </Button>
      </div>
    </div>
  );
}
