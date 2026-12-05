/**
 * Runs `fn` while holding an exclusive lock named `name`. Across tabs this uses the Web Locks API,
 * so two CRM tabs never refresh the session at the same moment. Where it's unavailable (old
 * browsers, jsdom) it falls back to a per-tab queue, which still serialises callers in this tab.
 */
export type WithLock = <T>(name: string, fn: () => Promise<T>) => Promise<T>;

const tabQueues = new Map<string, Promise<unknown>>();

export const withTabLock: WithLock = (name, fn) => {
  const previous = tabQueues.get(name) ?? Promise.resolve();
  const run = previous.then(fn, fn);
  // keep the chain alive whether this run succeeds or fails
  tabQueues.set(
    name,
    run.catch(() => undefined),
  );
  return run;
};

export const withLock: WithLock = (name, fn) => {
  if (typeof navigator !== "undefined" && navigator.locks?.request) {
    return navigator.locks.request(name, fn) as ReturnType<typeof fn>;
  }
  return withTabLock(name, fn);
};
