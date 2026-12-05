/**
 * Session lifecycle events, delivered to listeners in this tab and (via BroadcastChannel) in every
 * other open CRM tab. The tabs share one cookie jar, so when one tab's session ends they all have.
 *
 * - "session-ended": the refresh token was rejected (expired, revoked, missing)
 * - "logged-out": the user signed out in some tab
 */
export type AuthEvent = "session-ended" | "logged-out";
type Listener = (event: AuthEvent) => void;

const CHANNEL_NAME = "deli-auth";
const listeners = new Set<Listener>();

let channel: BroadcastChannel | null | undefined;
const getChannel = (): BroadcastChannel | null => {
  if (channel === undefined) {
    channel =
      typeof BroadcastChannel === "undefined"
        ? null
        : new BroadcastChannel(CHANNEL_NAME);
    channel?.addEventListener("message", (message: MessageEvent<AuthEvent>) =>
      listeners.forEach((listener) => listener(message.data)),
    );
  }
  return channel;
};

export const emitAuthEvent = (event: AuthEvent) => {
  listeners.forEach((listener) => listener(event)); // this tab
  getChannel()?.postMessage(event); // other tabs (BroadcastChannel never echoes to the sender)
};

/** Subscribes to auth events from any tab. Returns an unsubscribe function. */
export const onAuthEvent = (listener: Listener): (() => void) => {
  getChannel();
  listeners.add(listener);
  return () => listeners.delete(listener);
};
