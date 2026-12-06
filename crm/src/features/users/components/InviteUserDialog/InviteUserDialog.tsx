import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import type { Role } from "../../../auth/types";
import { toInviteUserRequest } from "../../api/user-mappers";
import { useInviteUser } from "../../hooks/user-hooks";
import { applyUserErrors } from "../../utils/user-errors";
import UserForm from "../UserForm/UserForm";
import {
  userFormDefaults,
  userFormSchema,
  type UserFormValues,
} from "../UserForm/schema";

interface InviteUserDialogProps {
  roles: Role[];
  onDone: () => unknown;
}

/** Modal content: POST /users, which creates the account and emails the invite. */
export default function InviteUserDialog({
  roles,
  onDone,
}: InviteUserDialogProps) {
  const invite = useInviteUser();
  const methods = useForm<UserFormValues>({
    resolver: zodResolver(userFormSchema),
    defaultValues: { ...userFormDefaults, role: roles[0] },
  });

  const onSubmit = (values: UserFormValues) =>
    invite.mutate(toInviteUserRequest(values), {
      onSuccess: () => onDone(),
      onError: (error) => applyUserErrors(methods.setError, error),
    });

  return (
    <UserForm
      mode="invite"
      methods={methods}
      onSubmit={onSubmit}
      onCancel={onDone}
      submitting={invite.isPending}
      roles={roles}
    />
  );
}
