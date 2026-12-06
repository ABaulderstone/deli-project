import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import type { Role } from "../../../auth/types";
import { useUpdateUser } from "../../hooks/user-hooks";
import {
  recoveryEmailValue,
  toUpdateUserRequest,
} from "../../api/user-mappers";
import type { User } from "../../types";
import { applyUserErrors } from "../../utils/user-errors";
import UserForm from "../UserForm/UserForm";
import { userFormSchema, type UserFormValues } from "../UserForm/schema";

interface EditUserDialogProps {
  user: User;
  /** the role options; just `[user.role]` when the signed-in user can't change it (shown as text) */
  roles: Role[];
  onDone: () => unknown;
}

/** Modal content: PATCH /users/{id}. */
export default function EditUserDialog({
  user,
  roles,
  onDone,
}: EditUserDialogProps) {
  const update = useUpdateUser();
  const methods = useForm<UserFormValues>({
    resolver: zodResolver(userFormSchema),
    defaultValues: {
      name: user.name,
      email: user.email,
      role: user.role,
      recoveryEmail: recoveryEmailValue(user),
    },
  });

  const onSubmit = (values: UserFormValues) => {
    const request = toUpdateUserRequest(values, user);
    if (Object.keys(request).length === 0) {
      onDone();
      return;
    }
    update.mutate(
      { id: user.id, request },
      {
        onSuccess: () => onDone(),
        onError: (error) => applyUserErrors(methods.setError, error),
      },
    );
  };

  return (
    <UserForm
      mode="edit"
      methods={methods}
      onSubmit={onSubmit}
      onCancel={onDone}
      submitting={update.isPending}
      roles={roles}
    />
  );
}
