import {
  faEnvelope,
  faEnvelopeCircleCheck,
  faKey,
  faPen,
  faUserCheck,
  faUserSlash,
} from "@fortawesome/free-solid-svg-icons";
import { Link } from "react-router";
import Badge from "../../../../ui/components/Badge/Badge";
import IconButton from "../../../../ui/components/IconButton/IconButton";
import { textLinkClasses } from "../../../../ui/styles/link";
import { capitalizeRole } from "../../../auth/components/UserMenu/role-label";
import type { CurrentUser } from "../../../auth/types";
import type { User } from "../../types";
import { userActions } from "../../utils/user-permissions";

export type UserAction =
  | "edit"
  | "toggle-active"
  | "resend-invite"
  | "send-reset"
  | "resend-recovery-confirmation";

interface UserListProps {
  /** sorted by the backend (name) */
  users: User[];
  currentUser: CurrentUser;
  onAction: (action: UserAction, user: User) => unknown;
}

/** Everyone, with status badges and only the actions the signed-in user may take. */
export default function UserList({
  users,
  currentUser,
  onAction,
}: UserListProps) {
  return (
    <ul
      aria-label="Users"
      className="border-line bg-surface divide-line divide-y rounded-xl border"
    >
      {users.map((user) => {
        const actions = userActions(currentUser, user);
        const self = user.id === currentUser.id;
        return (
          <li
            key={user.id}
            className="flex flex-wrap items-center gap-x-4 gap-y-2 px-4 py-3"
          >
            <div className="min-w-0 flex-1">
              <p className="text-heading truncate font-medium">
                {user.name}
                {self && <span className="text-body font-normal"> (you)</span>}
              </p>
              <p className="truncate text-xs">{user.email}</p>
              {user.recoveryEmail && (
                <p className="truncate text-xs">
                  Recovery: {user.recoveryEmail}
                  {!user.recoveryEmailVerified && " (not confirmed)"}
                </p>
              )}
            </div>
            <span className="text-xs">
              {user.role === "MAINTAINER"
                ? "Support account"
                : capitalizeRole(user.role)}
            </span>
            <div className="flex gap-1">
              {user.invitePending && <Badge>Invite pending</Badge>}
              <Badge variant={user.active ? "success" : "neutral"}>
                {user.active ? "Active" : "Deactivated"}
              </Badge>
            </div>
            {self ? (
              // your own account is managed on your profile, the same page for every role
              <Link to="/profile" className={textLinkClasses}>
                Your profile
              </Link>
            ) : (
              <div className="flex gap-1">
                {actions.edit && (
                  <IconButton
                    icon={faPen}
                    label={`Edit ${user.name}`}
                    onClick={() => onAction("edit", user)}
                  />
                )}
                {actions.resendInvite && (
                  <IconButton
                    icon={faEnvelope}
                    label={`Resend invite to ${user.name}`}
                    onClick={() => onAction("resend-invite", user)}
                  />
                )}
                {actions.resendRecoveryConfirmation && (
                  <IconButton
                    icon={faEnvelopeCircleCheck}
                    label={`Resend the recovery email confirmation to ${user.name}`}
                    onClick={() =>
                      onAction("resend-recovery-confirmation", user)
                    }
                  />
                )}
                {actions.sendPasswordReset && (
                  <IconButton
                    icon={faKey}
                    label={`Send ${user.name} a password reset`}
                    onClick={() => onAction("send-reset", user)}
                  />
                )}
                {actions.toggleActive && (
                  <IconButton
                    icon={user.active ? faUserSlash : faUserCheck}
                    label={`${user.active ? "Deactivate" : "Reactivate"} ${user.name}`}
                    variant={user.active ? "danger" : undefined}
                    onClick={() => onAction("toggle-active", user)}
                  />
                )}
              </div>
            )}
          </li>
        );
      })}
    </ul>
  );
}
