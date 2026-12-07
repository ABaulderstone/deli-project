import type { UseFormReturn } from "react-hook-form";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import { capitalizeRole } from "../../../auth/components/UserMenu/role-label";
import type { Role } from "../../../auth/types";
import type { ProfileDetailsValues } from "./schema";

interface ProfileDetailsFormProps {
  methods: UseFormReturn<ProfileDetailsValues>;
  onSubmit: (values: ProfileDetailsValues) => unknown;
  submitting?: boolean;
  /** "Changes saved." after a save; announced, since the region is always mounted */
  status?: string;
  /** read-only: an admin changes these */
  email: string;
  role: Role;
}

/** Your name (editable), sign-in email and role (read-only). Presentational. */
export default function ProfileDetailsForm({
  methods,
  onSubmit,
  submitting = false,
  status,
  email,
  role,
}: ProfileDetailsFormProps) {
  const {
    register,
    formState: { errors, isDirty },
  } = methods;

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error">{errors.root.server.message}</Alert>
      )}
      <Input
        label="Name"
        autoComplete="name"
        error={errors.name?.message}
        {...register("name")}
      />
      <dl className="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-2">
        <div>
          <dt className="text-heading font-medium">Sign-in email</dt>
          <dd className="break-all">{email}</dd>
        </div>
        <div>
          <dt className="text-heading font-medium">Role</dt>
          <dd>
            {role === "MAINTAINER" ? "Support account" : capitalizeRole(role)}
          </dd>
        </div>
      </dl>
      <p className="text-xs">
        To change your sign-in email or role, ask an admin.
      </p>
      <div className="flex items-center gap-3">
        <Button type="submit" disabled={!isDirty || submitting}>
          {submitting ? "Saving…" : "Save"}
        </Button>
        <p role="status" className="text-sm">
          {status}
        </p>
      </div>
    </Form>
  );
}
