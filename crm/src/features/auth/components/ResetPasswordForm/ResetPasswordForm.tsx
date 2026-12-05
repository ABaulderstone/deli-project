import type { ReactNode } from "react";
import type { UseFormReturn } from "react-hook-form";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import type { ResetPasswordFormValues } from "./schema";

interface ResetPasswordFormProps {
  methods: UseFormReturn<ResetPasswordFormValues>;
  onSubmit: (values: ResetPasswordFormValues) => unknown;
  submitting?: boolean;
  /** extra content under a server error, e.g. a link to request a new reset email */
  serverErrorAction?: ReactNode;
}

export default function ResetPasswordForm({
  methods,
  onSubmit,
  submitting = false,
  serverErrorAction,
}: ResetPasswordFormProps) {
  const {
    register,
    formState: { errors },
  } = methods;

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error">
          {errors.root.server.message}
          {serverErrorAction && <div className="mt-2">{serverErrorAction}</div>}
        </Alert>
      )}
      <Input
        label="New password"
        type="password"
        autoComplete="new-password"
        error={errors.newPassword?.message}
        {...register("newPassword")}
      />
      <p className="-mt-2 text-xs">
        8+ characters, with a number, a lowercase and an uppercase letter, and
        one of @ # $ % ^ & + = !
      </p>
      <Input
        label="Confirm new password"
        type="password"
        autoComplete="new-password"
        error={errors.confirmPassword?.message}
        {...register("confirmPassword")}
      />
      <Button type="submit" disabled={submitting}>
        {submitting ? "Saving…" : "Set new password"}
      </Button>
    </Form>
  );
}
