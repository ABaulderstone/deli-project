import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect } from "react";
import { emitAuthEvent, onAuthEvent } from "../../../lib/api/auth-events";
import {
  getCurrentUser,
  login,
  logout,
  requestPasswordReset,
  resetPassword,
} from "../api/auth-api";
import type { CurrentUser } from "../types";

export const CURRENT_USER_KEY = ["auth", "current-user"] as const;

/**
 * The signed-in user (`null` when signed out). Never goes stale on its own: it changes only on
 * login (invalidated), logout or session end (set to null by useAuthSync). Refetching on a timer
 * would just repeat the 401 → refresh → rejected dance for signed-out visitors.
 */
export function useCurrentUser() {
  return useQuery({
    queryKey: CURRENT_USER_KEY,
    queryFn: getCurrentUser,
    staleTime: Infinity,
  });
}

/**
 * Keeps this tab in step with session events from any tab: when a session ends or someone logs
 * out, drop every cached query and mark the user as signed out. RequireAuth then redirects to
 * /login. Mounted once, at the root of the route tree.
 */
export function useAuthSync() {
  const queryClient = useQueryClient();
  useEffect(
    () =>
      onAuthEvent(() => {
        queryClient.removeQueries({
          predicate: (query) => query.queryKey[0] !== CURRENT_USER_KEY[0],
        });
        // a value, not a removal: removing would make the mounted query refetch, get a 401 and
        // end the session again, in a loop
        queryClient.setQueryData<CurrentUser | null>(CURRENT_USER_KEY, null);
      }),
    [queryClient],
  );
}

export function useLogin() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: login,
    // refetch who's signed in; the login page redirects as soon as there's a user
    onSuccess: () =>
      queryClient.invalidateQueries({ queryKey: CURRENT_USER_KEY }),
  });
}

export function useLogout() {
  return useMutation({
    mutationFn: logout,
    // even if the request failed (e.g. offline), sign this browser out locally
    onSettled: () => emitAuthEvent("logged-out"),
  });
}

export function useRequestPasswordReset() {
  return useMutation({ mutationFn: requestPasswordReset });
}

export function useResetPassword() {
  return useMutation({
    mutationFn: ({
      token,
      newPassword,
    }: {
      token: string;
      newPassword: string;
    }) => resetPassword(token, newPassword),
  });
}
