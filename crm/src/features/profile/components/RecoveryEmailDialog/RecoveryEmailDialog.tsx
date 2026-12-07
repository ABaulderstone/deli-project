import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { applyServerErrors } from "../../../../lib/form-errors";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import type { CurrentUser } from "../../../auth/types";
import { useUpdateRecoveryEmail } from "../../hooks/profile-hooks";
import {
  RECOVERY_EMAIL_FIELDS,
  removeRecoveryEmailSchema,
  setRecoveryEmailSchema,
  type RecoveryEmailValues,
} from "./schema";

interface RecoveryEmailDialogProps {
  mode: "set" | "remove";
  user: CurrentUser;
  /** `message` says what happened, for the card's status line */
  onDone: (message?: string) => unknown;
}

/**
 * Modal content: PUT /users/me/recovery-email. Both modes ask for the current password, because a
 * recovery email is a way back into the account. A wrong password lands on its field; five in a
 * row (429) shows the API's "try again in N minutes".
 */
export default function RecoveryEmailDialog({
  mode,
  user,
  onDone,
}: RecoveryEmailDialogProps) {
  const update = useUpdateRecoveryEmail();
  const methods = useForm<RecoveryEmailValues>({
    resolver: zodResolver(
      mode === "set"
        ? setRecoveryEmailSchema(user.email)
        : removeRecoveryEmailSchema,
    ),
    defaultValues: {
      recoveryEmail: mode === "set" ? (user.recoveryEmail ?? "") : "",
      currentPassword: "",
    },
  });
  const { errors } = methods.formState;

  const onSubmit = (values: RecoveryEmailValues) =>
    update.mutate(values, {
      onSuccess: (saved) =>
        onDone(
          saved.recoveryEmail === null
            ? "Recovery email removed."
            : saved.recoveryEmail === user.recoveryEmail?.toLowerCase()
              ? undefined // the same address: the API changed and sent nothing
              : `We've sent a confirmation link to ${saved.recoveryEmail}.`,
        ),
      onError: (error) =>
        applyServerErrors(methods.setError, error, RECOVERY_EMAIL_FIELDS),
    });

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error">{errors.root.server.message}</Alert>
      )}
      {mode === "set" ? (
        <Input
          label="Recovery email"
          type="email"
          autoComplete="email"
          hint="We'll email it a link to confirm it's yours."
          error={errors.recoveryEmail?.message}
          data-autofocus
          {...methods.register("recoveryEmail")}
        />
      ) : (
        <p className="text-sm">
          Password reset links will only go to your sign-in email, {user.email}.
        </p>
      )}
      <Input
        label="Current password"
        type="password"
        autoComplete="current-password"
        error={errors.currentPassword?.message}
        data-autofocus={mode === "remove" ? true : undefined}
        {...methods.register("currentPassword")}
      />
      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={() => onDone()}>
          Cancel
        </Button>
        <Button type="submit" disabled={update.isPending}>
          {update.isPending
            ? "Saving…"
            : mode === "set"
              ? "Save"
              : "Remove recovery email"}
        </Button>
      </div>
    </Form>
  );
}
