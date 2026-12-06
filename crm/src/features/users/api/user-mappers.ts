import type { UserFormValues } from "../components/UserForm/schema";
import type { UpdateUserRequest, User } from "../types";

/** Only what changed goes in the PATCH (comparing with the original, not react-hook-form's dirty state). */
export const toUpdateUserRequest = (
  values: UserFormValues,
  original: User,
): UpdateUserRequest => ({
  ...(values.name !== original.name && { name: values.name }),
  ...(values.email.toLowerCase() !== original.email.toLowerCase() && {
    email: values.email,
  }),
  ...(values.role !== original.role && { role: values.role }),
});
