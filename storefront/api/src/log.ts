import type { Deps } from "./handler.ts";

/** What the handler logs to: `info`, `warn` and `error`. */
export type Log = Deps["log"];

/**
 * The handler's logger from the Functions `InvocationContext`. Its `log`/`warn`/`error` are methods
 * that use `this`, so they're called through the context here, never passed on bare: a detached
 * `context.warn` throws when called, which made every queued enquiry answer 500 on staging (the
 * enquiry was saved; the "no email" warning after it crashed). The dev server's `console` doesn't
 * care, which is why only Azure showed it.
 */
export function contextLog(context: {
  log(...args: unknown[]): void;
  warn(...args: unknown[]): void;
  error(...args: unknown[]): void;
}): Log {
  return {
    info: (...args: unknown[]) => context.log(...args),
    warn: (...args: unknown[]) => context.warn(...args),
    error: (...args: unknown[]) => context.error(...args),
  };
}
