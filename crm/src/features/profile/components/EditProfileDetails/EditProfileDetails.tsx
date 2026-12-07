import { zodResolver } from "@hookform/resolvers/zod";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { applyServerErrors } from "../../../../lib/form-errors";
import type { CurrentUser } from "../../../auth/types";
import { useUpdateProfile } from "../../hooks/profile-hooks";
import ProfileDetailsForm from "../ProfileDetailsForm/ProfileDetailsForm";
import {
  PROFILE_DETAILS_FIELDS,
  profileDetailsSchema,
  type ProfileDetailsValues,
} from "../ProfileDetailsForm/schema";

/** Wires the details form to PATCH /users/me. Started from the user once; reset to what was saved. */
export default function EditProfileDetails({ user }: { user: CurrentUser }) {
  const update = useUpdateProfile();
  const [status, setStatus] = useState<string>();
  const methods = useForm<ProfileDetailsValues>({
    resolver: zodResolver(profileDetailsSchema),
    defaultValues: { name: user.name },
  });

  const onSubmit = ({ name }: ProfileDetailsValues) => {
    setStatus(undefined);
    update.mutate(
      { name },
      {
        onSuccess: (saved) => {
          methods.reset({ name: saved.name });
          setStatus("Changes saved.");
        },
        onError: (error) =>
          applyServerErrors(methods.setError, error, PROFILE_DETAILS_FIELDS),
      },
    );
  };

  return (
    <ProfileDetailsForm
      methods={methods}
      onSubmit={onSubmit}
      submitting={update.isPending}
      status={status}
      email={user.email}
      role={user.role}
    />
  );
}
