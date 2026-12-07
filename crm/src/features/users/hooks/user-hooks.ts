import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { CURRENT_USER_KEY } from "../../auth/hooks/auth-hooks";
import {
  getUsers,
  inviteUser,
  resendInvite,
  resendRecoveryEmailConfirmation,
  sendPasswordReset,
  updateUser,
} from "../api/user-api";
import type { UpdateUserRequest } from "../types";
import { USERS_KEY } from "./query-keys";

export { USERS_KEY };

export function useUsers() {
  return useQuery({ queryKey: USERS_KEY, queryFn: getUsers });
}

export function useInviteUser() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: inviteUser,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: USERS_KEY }),
  });
}

/** Also refreshes the current user, in case you renamed yourself (the header shows your name). */
export function useUpdateUser() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, request }: { id: string; request: UpdateUserRequest }) =>
      updateUser(id, request),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: USERS_KEY }),
        queryClient.invalidateQueries({ queryKey: CURRENT_USER_KEY }),
      ]),
  });
}

export function useResendInvite() {
  return useMutation({ mutationFn: resendInvite });
}

export function useSendPasswordReset() {
  return useMutation({ mutationFn: sendPasswordReset });
}

export function useResendRecoveryEmailConfirmation() {
  return useMutation({ mutationFn: resendRecoveryEmailConfirmation });
}
