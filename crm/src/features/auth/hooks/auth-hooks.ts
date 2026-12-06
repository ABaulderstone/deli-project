import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect } from "react";
import { emitAuthEvent, onAuthEvent } from "../../../lib/api/auth-events";
import {
  confirmMfaSetup,
  getCurrentUser,
  login,
  startMfaSetup,
  verifyMfa,
  logout,
  requestPasswordReset,
  resetPassword,
  confirmRecoveryEmail,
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

/** Re-reads who's signed in; the sign-in pages redirect as soon as there's a user. */
const refreshCurrentUser = (queryClient: ReturnType<typeof useQueryClient>) =>
  queryClient.invalidateQueries({ queryKey: CURRENT_USER_KEY });

/**
 * Most accounts are signed in by the password. The maintainer's response says a second step is
 * needed instead (`MFA_REQUIRED` / `MFA_SETUP_REQUIRED`), and the page moves on to it.
 */
export function useLogin() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: login,
    onSuccess: (response) =>
      response.status === "SIGNED_IN"
        ? refreshCurrentUser(queryClient)
        : undefined,
  });
}

export function useVerifyMfa() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: verifyMfa,
    onSuccess: () => refreshCurrentUser(queryClient),
  });
}

/**
 * The setup secret, fetched once per visit. A query rather than a mutation: React's StrictMode
 * runs effects twice in development, and two setup calls would replace the secret behind the QR
 * code. Queries with the same key are deduplicated, and it's never refetched.
 */
export function useMfaSetup() {
  return useQuery({
    queryKey: ["auth", "mfa-setup"],
    queryFn: startMfaSetup,
    staleTime: Infinity,
    gcTime: 0,
    retry: false,
    refetchOnWindowFocus: false,
  });
}

/**
 * Doesn't refresh the current user itself: the page shows the recovery codes first, and calls
 * `refreshCurrentUser` (via `useFinishSignIn`) when they've been saved.
 */
export function useConfirmMfaSetup() {
  return useMutation({ mutationFn: confirmMfaSetup });
}

export function useFinishSignIn() {
  const queryClient = useQueryClient();
  return () => refreshCurrentUser(queryClient);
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

export function useConfirmRecoveryEmail() {
  return useMutation({ mutationFn: confirmRecoveryEmail });
}
