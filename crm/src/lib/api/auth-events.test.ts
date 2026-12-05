import { describe, expect, it, vi } from "vitest";
import { emitAuthEvent, onAuthEvent } from "./auth-events";

describe("auth events", () => {
  it("delivers events to listeners in this tab until they unsubscribe", () => {
    const listener = vi.fn();
    const unsubscribe = onAuthEvent(listener);

    emitAuthEvent("session-ended");
    unsubscribe();
    emitAuthEvent("logged-out");

    expect(listener).toHaveBeenCalledExactlyOnceWith("session-ended");
  });

  it("receives events broadcast by another tab", async () => {
    const listener = vi.fn();
    const unsubscribe = onAuthEvent(listener);
    // a second channel on the same name stands in for another tab
    const otherTab = new BroadcastChannel("deli-auth");

    otherTab.postMessage("logged-out");

    await vi.waitFor(() => expect(listener).toHaveBeenCalledWith("logged-out"));
    unsubscribe();
    otherTab.close();
  });
});
