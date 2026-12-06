import { faUserPlus } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { useState } from "react";
import { useCurrentUser } from "../../features/auth/hooks/auth-hooks";
import type { CurrentUser } from "../../features/auth/types";
import EditUserDialog from "../../features/users/components/EditUserDialog/EditUserDialog";
import InviteUserDialog from "../../features/users/components/InviteUserDialog/InviteUserDialog";
import SendUserEmailDialog from "../../features/users/components/SendUserEmailDialog/SendUserEmailDialog";
import ToggleUserActiveDialog from "../../features/users/components/ToggleUserActiveDialog/ToggleUserActiveDialog";
import UserList from "../../features/users/components/UserList/UserList";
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
  | { type: "resend-invite"; user: User }
  | { type: "send-reset"; user: User };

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
          onAction={(type, user) => setModal({ type, user })}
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
        title={
          modal?.type === "resend-invite"
            ? "Resend invite?"
            : "Send password reset?"
        }
        open={modal?.type === "resend-invite" || modal?.type === "send-reset"}
        onClose={close}
      >
        {(modal?.type === "resend-invite" || modal?.type === "send-reset") && (
          <SendUserEmailDialog
            user={modal.user}
            kind={modal.type === "resend-invite" ? "invite" : "reset"}
            onDone={close}
          />
        )}
      </Modal>
    </>
  );
}
