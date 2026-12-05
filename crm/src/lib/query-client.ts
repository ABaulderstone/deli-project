import { QueryClient } from "@tanstack/react-query";

const statusOf = (error: unknown): number | undefined =>
  typeof error === "object" &&
  error !== null &&
  "status" in error &&
  typeof error.status === "number"
    ? error.status
    : undefined;

/**
 * Retry a failed query once, but never for 4xx: a 401/403/404/409 won't fix itself, and
 * retrying a 401 would race the auth refresh flow (Phase 2). Network errors and 5xx get
 * one retry.
 */
export const shouldRetry = (failureCount: number, error: unknown): boolean => {
  const status = statusOf(error);
  if (status !== undefined && status >= 400 && status < 500) return false;
  return failureCount < 1;
};

/** `retryDelay` is overridable so tests can exercise the retry without waiting for it. */
export const createQueryClient = (options: { retryDelay?: number } = {}) =>
  new QueryClient({
    defaultOptions: {
      queries: {
        staleTime: 30_000,
        retry: shouldRetry,
        ...(options.retryDelay !== undefined && {
          retryDelay: options.retryDelay,
        }),
      },
      mutations: {
        // writes are never retried automatically: a timed-out POST may already have succeeded
        retry: false,
      },
    },
  });

export const queryClient = createQueryClient();
