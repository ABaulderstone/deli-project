import type { UseFormReturn } from "react-hook-form";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import Select from "../../../../ui/components/Form/Select/Select";
import type { Role } from "../../../auth/types";
import { capitalizeRole } from "../../../auth/components/UserMenu/role-label";
import type { UserFormValues } from "./schema";

interface UserFormProps {
  mode: "invite" | "edit";
  methods: UseFormReturn<UserFormValues>;
  onSubmit: (values: UserFormValues) => unknown;
  onCancel: () => unknown;
  submitting?: boolean;
  /** the roles the signed-in user may give; with one (or none) the role isn't a choice */
  roles: Role[];
}

const roleHints: Record<Role, string> = {
  EDITOR: "Editors manage the catalog: categories, products and images.",
  ADMIN: "Admins can also invite and manage editors.",
  MAINTAINER: "The support account.",
};

export default function UserForm({
  mode,
  methods,
  onSubmit,
  onCancel,
  submitting = false,
  roles,
}: UserFormProps) {
  const {
    register,
    watch,
    formState: { errors },
  } = methods;
  const role = watch("role");

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error">{errors.root.server.message}</Alert>
      )}
      <Input
        label="Name"
        autoComplete="off"
        data-autofocus
        error={errors.name?.message}
        {...register("name")}
      />
      <Input
        label="Email"
        type="email"
        autoComplete="off"
        hint={
          mode === "invite"
            ? "They'll get an email with a link to choose their password."
            : undefined
        }
        error={errors.email?.message}
        {...register("email")}
      />
      <Input
        label="Recovery email (optional)"
        type="email"
        autoComplete="off"
        hint="A second address, e.g. personal, for password resets if they lose access to the first. We'll email it a link to confirm it, and it's only used once confirmed."
        error={errors.recoveryEmail?.message}
        {...register("recoveryEmail")}
      />
      {roles.length > 1 ? (
        <Select label="Role" error={errors.role?.message} {...register("role")}>
          {roles.map((option) => (
            <option key={option} value={option}>
              {capitalizeRole(option)}
            </option>
          ))}
        </Select>
      ) : (
        <p className="text-sm">
          Role: <strong className="text-heading">{capitalizeRole(role)}</strong>
        </p>
      )}
      <p className="text-xs">{roleHints[role]}</p>
      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={onCancel}>
          Cancel
        </Button>
        <Button type="submit" disabled={submitting}>
          {mode === "invite"
            ? submitting
              ? "Sending invite…"
              : "Send invite"
            : submitting
              ? "Saving…"
              : "Save"}
        </Button>
      </div>
    </Form>
  );
}
