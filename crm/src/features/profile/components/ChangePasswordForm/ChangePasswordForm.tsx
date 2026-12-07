import type { UseFormReturn } from "react-hook-form";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import { PASSWORD_RULES_HINT } from "../../../auth/utils/password-rules";
import type { ChangePasswordValues } from "./schema";

interface ChangePasswordFormProps {
  methods: UseFormReturn<ChangePasswordValues>;
  onSubmit: (values: ChangePasswordValues) => unknown;
  submitting?: boolean;
  /** shown after a change; the region is always mounted, so it's announced */
  status?: string;
}

/** Current password, then the new one twice. Presentational. */
export default function ChangePasswordForm({
  methods,
  onSubmit,
  submitting = false,
  status,
}: ChangePasswordFormProps) {
  const {
    register,
    formState: { errors },
  } = methods;

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error">{errors.root.server.message}</Alert>
      )}
      <Input
        label="Current password"
        type="password"
        autoComplete="current-password"
        error={errors.currentPassword?.message}
        {...register("currentPassword")}
      />
      <Input
        label="New password"
        type="password"
        autoComplete="new-password"
        hint={PASSWORD_RULES_HINT}
        error={errors.newPassword?.message}
        {...register("newPassword")}
      />
      <Input
        label="Confirm new password"
        type="password"
        autoComplete="new-password"
        error={errors.confirmPassword?.message}
        {...register("confirmPassword")}
      />
      <div className="flex flex-wrap items-center gap-3">
        <Button type="submit" disabled={submitting}>
          {submitting ? "Changing…" : "Change password"}
        </Button>
        <p role="status" className="text-sm">
          {status}
        </p>
      </div>
    </Form>
  );
}
