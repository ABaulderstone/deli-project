import type { UserFormValues } from "../components/UserForm/schema";
import type { InviteUserRequest, UpdateUserRequest, User } from "../types";

/** The invite body: a blank recovery email is left out (none). */
export const toInviteUserRequest = ({
  recoveryEmail,
  ...rest
}: UserFormValues): InviteUserRequest => ({
  ...rest,
  ...(recoveryEmail !== "" && { recoveryEmail }),
});

/** The form's value for an account's recovery email ("" when it has none). */
export const recoveryEmailValue = (user: User) => user.recoveryEmail ?? "";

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
  // "" clears it
  ...(values.recoveryEmail.toLowerCase() !==
    recoveryEmailValue(original).toLowerCase() && {
    recoveryEmail: values.recoveryEmail,
  }),
});
