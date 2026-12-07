import { useState } from "react";
import { useCurrentUser } from "../../features/auth/hooks/auth-hooks";
import ChangePassword from "../../features/profile/components/ChangePassword/ChangePassword";
import EditProfileDetails from "../../features/profile/components/EditProfileDetails/EditProfileDetails";
import OtherSessionsCard from "../../features/profile/components/OtherSessionsCard/OtherSessionsCard";
import RecoveryEmailCard from "../../features/profile/components/RecoveryEmailCard/RecoveryEmailCard";
import RecoveryEmailDialog from "../../features/profile/components/RecoveryEmailDialog/RecoveryEmailDialog";
import { useResendRecoveryEmailConfirmation } from "../../features/profile/hooks/profile-hooks";
import Alert from "../../ui/components/Alert/Alert";
import Modal from "../../ui/components/Modal/Modal";
import PageHeader from "../../ui/components/PageHeader/PageHeader";

type ModalState = null | { type: "set-recovery" } | { type: "remove-recovery" };

/**
 * Your own account, for every role (reached from the account menu). Each section saves on its
 * own: the details form, the password form, recovery email dialogs and "sign out everywhere else".
 * The signed-in user is always loaded here (RequireAuth), and the recovery email responses update
 * it, so the card re-renders from the cache.
 */
export default function ProfilePage() {
  const { data: user } = useCurrentUser();
  const resend = useResendRecoveryEmailConfirmation();
  const [modal, setModal] = useState<ModalState>(null);
  const [recoveryStatus, setRecoveryStatus] = useState<string>();
  if (!user) return null;

  const closeModal = (message?: string) => {
    setModal(null);
    if (message) setRecoveryStatus(message);
  };

  return (
    <>
      <PageHeader
        title="Your profile"
        description="Your name, password and recovery email."
      />
      <div className="flex max-w-3xl flex-col gap-8">
        <section aria-labelledby="details-heading">
          <h2 id="details-heading" className="mb-3 text-lg font-semibold">
            Details
          </h2>
          <div className="border-line bg-surface rounded-xl border p-4">
            <EditProfileDetails user={user} />
          </div>
        </section>

        <section aria-labelledby="password-heading">
          <h2 id="password-heading" className="mb-3 text-lg font-semibold">
            Password
          </h2>
          <div className="border-line bg-surface rounded-xl border p-4">
            <ChangePassword />
          </div>
        </section>

        <section aria-labelledby="recovery-heading">
          <h2 id="recovery-heading" className="mb-3 text-lg font-semibold">
            Recovery email
          </h2>
          {resend.isError && (
            <div className="mb-3">
              <Alert variant="error">{resend.error.message}</Alert>
            </div>
          )}
          <RecoveryEmailCard
            user={user}
            onSet={() => setModal({ type: "set-recovery" })}
            onRemove={() => setModal({ type: "remove-recovery" })}
            onResend={() =>
              resend.mutate(undefined, {
                onSuccess: () =>
                  setRecoveryStatus(
                    `We've sent a new confirmation link to ${user.recoveryEmail}.`,
                  ),
              })
            }
            resending={resend.isPending}
            status={recoveryStatus}
          />
        </section>

        <section aria-labelledby="sessions-heading">
          <h2 id="sessions-heading" className="mb-3 text-lg font-semibold">
            Other devices
          </h2>
          <OtherSessionsCard />
        </section>
      </div>

      <Modal
        open={modal?.type === "set-recovery"}
        onClose={() => closeModal()}
        title={
          user.recoveryEmail ? "Change recovery email" : "Add a recovery email"
        }
      >
        <RecoveryEmailDialog mode="set" user={user} onDone={closeModal} />
      </Modal>
      <Modal
        open={modal?.type === "remove-recovery"}
        onClose={() => closeModal()}
        title="Remove recovery email"
      >
        <RecoveryEmailDialog mode="remove" user={user} onDone={closeModal} />
      </Modal>
    </>
  );
}
