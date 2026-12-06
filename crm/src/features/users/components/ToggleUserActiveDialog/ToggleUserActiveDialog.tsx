import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import { useUpdateUser } from "../../hooks/user-hooks";
import type { User } from "../../types";

interface ToggleUserActiveDialogProps {
  user: User;
  /** this is the only active admin: the API would refuse, so explain instead of offering it */
  onlyActiveAdmin: boolean;
  onDone: () => unknown;
}

/**
 * Modal content: deactivates (signs them out everywhere and blocks sign-in) or reactivates an
 * account. Cancel is the focused default.
 */
export default function ToggleUserActiveDialog({
  user,
  onlyActiveAdmin,
  onDone,
}: ToggleUserActiveDialogProps) {
  const update = useUpdateUser();
  const deactivating = user.active;
  const support = user.role === "MAINTAINER";

  if (deactivating && onlyActiveAdmin) {
    return (
      <div className="flex flex-col gap-4">
        <p className="text-sm">
          <strong className="text-heading">{user.name}</strong> is the only
          active admin, so they can't be deactivated. Ask the maintainer to make
          someone else an admin first.
        </p>
        <div className="flex justify-end">
          <Button variant="secondary" data-autofocus onClick={onDone}>
            OK
          </Button>
        </div>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-4">
      {update.isError && (
        <Alert
          variant="error"
          title={
            deactivating
              ? "Couldn't deactivate this account"
              : "Couldn't reactivate this account"
          }
        >
          {update.error.message}
        </Alert>
      )}
      <p className="text-sm">
        {deactivating ? (
          <>
            <strong className="text-heading">{user.name}</strong> will be signed
            out everywhere and won't be able to sign in until the account is
            reactivated.
            {support &&
              " This is the support account: the maintainer won't be able to help until it's reactivated."}
          </>
        ) : (
          <>
            <strong className="text-heading">{user.name}</strong> will be able
            to sign in again.
          </>
        )}
      </p>
      <div className="flex justify-end gap-2">
        <Button variant="secondary" data-autofocus onClick={onDone}>
          Cancel
        </Button>
        <Button
          variant={deactivating ? "danger" : "primary"}
          disabled={update.isPending}
          onClick={() =>
            update.mutate(
              { id: user.id, request: { active: !user.active } },
              { onSuccess: () => onDone() },
            )
          }
        >
          {update.isPending
            ? deactivating
              ? "Deactivating…"
              : "Reactivating…"
            : deactivating
              ? "Deactivate"
              : "Reactivate"}
        </Button>
      </div>
    </div>
  );
}
