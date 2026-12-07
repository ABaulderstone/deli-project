import { useMutation, useQueryClient } from "@tanstack/react-query";
import { CURRENT_USER_KEY } from "../../auth/hooks/auth-hooks";
import type { CurrentUser } from "../../auth/types";
import { USERS_KEY } from "../../users/hooks/query-keys";
import {
  changePassword,
  resendRecoveryEmailConfirmation,
  signOutOtherSessions,
  updateProfile,
  updateRecoveryEmail,
} from "../api/profile-api";

/**
 * The response is you, so it becomes the current user directly (the header shows your name), and
 * the Users list (which shows you too) is refetched.
 */
function useSetCurrentUser() {
  const queryClient = useQueryClient();
  return (user: CurrentUser) => {
    queryClient.setQueryData<CurrentUser | null>(CURRENT_USER_KEY, user);
    return queryClient.invalidateQueries({ queryKey: USERS_KEY });
  };
}

export function useUpdateProfile() {
  const setCurrentUser = useSetCurrentUser();
  return useMutation({ mutationFn: updateProfile, onSuccess: setCurrentUser });
}

export function useChangePassword() {
  return useMutation({ mutationFn: changePassword });
}

export function useUpdateRecoveryEmail() {
  const setCurrentUser = useSetCurrentUser();
  return useMutation({
    mutationFn: updateRecoveryEmail,
    onSuccess: setCurrentUser,
  });
}

export function useResendRecoveryEmailConfirmation() {
  return useMutation({ mutationFn: resendRecoveryEmailConfirmation });
}

export function useSignOutOtherSessions() {
  return useMutation({ mutationFn: signOutOtherSessions });
}
