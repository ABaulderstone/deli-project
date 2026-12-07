import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import { useSignOutOtherSessions } from "../../hooks/profile-hooks";

/** "Sign out everywhere else": ends every session except this one. Nothing to confirm: this device stays signed in. */
export default function OtherSessionsCard() {
  const signOut = useSignOutOtherSessions();

  return (
    <div className="border-line bg-surface flex flex-col items-start gap-3 rounded-xl border p-4">
      <p className="text-sm">
        Signed in on a shared computer, or lost a device? Sign out everywhere
        except here. Other devices may stay signed in for up to 15 minutes.
      </p>
      {signOut.isError && (
        <Alert variant="error">{signOut.error.message}</Alert>
      )}
      <div className="flex flex-wrap items-center gap-3">
        <Button
          variant="secondary"
          onClick={() => signOut.mutate()}
          disabled={signOut.isPending}
        >
          {signOut.isPending ? "Signing out…" : "Sign out everywhere else"}
        </Button>
        <p role="status" className="text-sm">
          {signOut.isSuccess ? "Signed out on every other device." : ""}
        </p>
      </div>
    </div>
  );
}
