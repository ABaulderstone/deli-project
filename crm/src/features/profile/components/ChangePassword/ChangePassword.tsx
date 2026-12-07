import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { applyServerErrors } from "../../../../lib/form-errors";
import { useChangePassword } from "../../hooks/profile-hooks";
import ChangePasswordForm from "../ChangePasswordForm/ChangePasswordForm";
import {
  CHANGE_PASSWORD_FIELDS,
  changePasswordDefaults,
  changePasswordSchema,
  type ChangePasswordValues,
} from "../ChangePasswordForm/schema";

export const PASSWORD_CHANGED_STATUS =
  "Password changed. You've been signed out on every other device.";

/**
 * Wires the form to POST /users/me/password. This device stays signed in, so afterwards the form
 * is just cleared. A wrong current password lands on its field; five in a row (429) shows the
 * API's "try again in N minutes" above the form.
 */
export default function ChangePassword() {
  const change = useChangePassword();
  const [status, setStatus] = useState<string>();
  const methods = useForm<ChangePasswordValues>({
    resolver: zodResolver(changePasswordSchema),
    defaultValues: changePasswordDefaults,
  });

  const onSubmit = ({ currentPassword, newPassword }: ChangePasswordValues) => {
    setStatus(undefined);
    change.mutate(
      { currentPassword, newPassword },
      {
        onSuccess: () => {
          methods.reset(changePasswordDefaults);
          setStatus(PASSWORD_CHANGED_STATUS);
        },
        onError: (error) =>
          applyServerErrors(methods.setError, error, CHANGE_PASSWORD_FIELDS),
      },
    );
  };

  return (
    <ChangePasswordForm
      methods={methods}
      onSubmit={onSubmit}
      submitting={change.isPending}
      status={status}
    />
  );
}
