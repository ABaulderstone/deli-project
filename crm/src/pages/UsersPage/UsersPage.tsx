import { faUserPlus } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { useState } from "react";
import { useCurrentUser } from "../../features/auth/hooks/auth-hooks";
import type { CurrentUser } from "../../features/auth/types";
import EditUserDialog from "../../features/users/components/EditUserDialog/EditUserDialog";
import InviteUserDialog from "../../features/users/components/InviteUserDialog/InviteUserDialog";
import SendUserEmailDialog, {
  type UserEmailKind,
} from "../../features/users/components/SendUserEmailDialog/SendUserEmailDialog";
import ToggleUserActiveDialog from "../../features/users/components/ToggleUserActiveDialog/ToggleUserActiveDialog";
import UserList, {
  type UserAction,
} from "../../features/users/components/UserList/UserList";
import { useUsers } from "../../features/users/hooks/user-hooks";
import type { User } from "../../features/users/types";
import {
  assignableRoles,
  canManageUsers,
  isOnlyActiveAdmin,
  userActions,
} from "../../features/users/utils/user-permissions";
import Alert from "../../ui/components/Alert/Alert";
import Button from "../../ui/components/Button/Button";
import Modal from "../../ui/components/Modal/Modal";
import PageHeader from "../../ui/components/PageHeader/PageHeader";
import Spinner from "../../ui/components/Spinner/Spinner";

type ModalState =
  | null
  | { type: "invite" }
  | { type: "edit"; user: User }
  | { type: "toggle-active"; user: User }
  | { type: "send-email"; kind: UserEmailKind; user: User };

const emailKinds: Partial<Record<UserAction, UserEmailKind>> = {
  "resend-invite": "invite",
  "send-reset": "reset",
  "resend-recovery-confirmation": "recovery-confirmation",
};

const emailTitles: Record<UserEmailKind, string> = {
  invite: "Resend invite?",
  reset: "Send password reset?",
  "recovery-confirmation": "Resend recovery email confirmation?",
};

export default function UsersPage() {
  const { data: currentUser } = useCurrentUser();

  // the nav hides this page from editors; a typed-in URL gets this (the API would 403 anyway)
  if (!currentUser || !canManageUsers(currentUser.role)) {
    return (
      <>
        <PageHeader title="Users" />
        <Alert variant="info">
          Only admins can manage users. Ask an admin if you need an account
          changed.
        </Alert>
      </>
    );
  }
  return <ManageUsers currentUser={currentUser} />;
}

function ManageUsers({ currentUser }: { currentUser: CurrentUser }) {
  const users = useUsers();
  const [modal, setModal] = useState<ModalState>(null);
  const close = () => setModal(null);
  const roles = assignableRoles(currentUser.role);

  const editRoles = (user: User) =>
    userActions(currentUser, user).editRole ? roles : [user.role];

  return (
    <>
      <PageHeader
        title="Users"
        description={
          currentUser.role === "MAINTAINER"
            ? "Invite and manage staff accounts, including admins."
            : "Invite editors and manage their accounts."
        }
        actions={
          <Button onClick={() => setModal({ type: "invite" })}>
            <FontAwesomeIcon icon={faUserPlus} className="mr-2" />
            Invite user
          </Button>
        }
      />

      {users.isPending ? (
        <Spinner label="Loading users" />
      ) : users.isError ? (
        <div className="flex flex-col items-start gap-3">
          <Alert variant="error" title="Couldn't load users">
            {users.error.message}
          </Alert>
          <Button
            variant="secondary"
            onClick={() => users.refetch()}
            disabled={users.isFetching}
          >
            Try again
          </Button>
        </div>
      ) : (
        <UserList
          users={users.data}
          currentUser={currentUser}
          onAction={(action, user) => {
            const kind = emailKinds[action];
            if (kind) {
              setModal({ type: "send-email", kind, user });
            } else if (action === "edit" || action === "toggle-active") {
              setModal({ type: action, user });
            }
          }}
        />
      )}

      <Modal
        title="Invite user"
        open={modal?.type === "invite"}
        onClose={close}
      >
        <InviteUserDialog roles={roles} onDone={close} />
      </Modal>
      <Modal
        title={modal?.type === "edit" ? `Edit ${modal.user.name}` : "Edit user"}
        open={modal?.type === "edit"}
        onClose={close}
      >
        {modal?.type === "edit" && (
          <EditUserDialog
            user={modal.user}
            roles={editRoles(modal.user)}
            onDone={close}
          />
        )}
      </Modal>
      <Modal
        title={
          modal?.type === "toggle-active"
            ? `${modal.user.active ? "Deactivate" : "Reactivate"} ${modal.user.name}?`
            : "Change account"
        }
        open={modal?.type === "toggle-active"}
        onClose={close}
      >
        {modal?.type === "toggle-active" && (
          <ToggleUserActiveDialog
            user={modal.user}
            onlyActiveAdmin={isOnlyActiveAdmin(modal.user, users.data ?? [])}
            onDone={close}
          />
        )}
      </Modal>
      <Modal
        title={modal?.type === "send-email" ? emailTitles[modal.kind] : ""}
        open={modal?.type === "send-email"}
        onClose={close}
      >
        {modal?.type === "send-email" && (
          <SendUserEmailDialog
            user={modal.user}
            kind={modal.kind}
            onDone={close}
          />
        )}
      </Modal>
    </>
  );
}
