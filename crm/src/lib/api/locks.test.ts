import { describe, expect, it } from "vitest";
import { withTabLock } from "./locks";

const tick = () => new Promise((resolve) => setTimeout(resolve, 0));

describe("withTabLock", () => {
  it("runs callers for the same lock one at a time, in order", async () => {
    const events: string[] = [];
    const task = (name: string) => async () => {
      events.push(`${name}:start`);
      await tick();
      events.push(`${name}:end`);
      return name;
    };

    const results = await Promise.all([
      withTabLock("lock-a", task("first")),
      withTabLock("lock-a", task("second")),
    ]);

    expect(results).toEqual(["first", "second"]);
    expect(events).toEqual([
      "first:start",
      "first:end",
      "second:start",
      "second:end",
    ]);
  });

  it("keeps serving the lock after a caller fails", async () => {
    const failing = withTabLock("lock-b", async () => {
      throw new Error("boom");
    });
    const next = withTabLock("lock-b", async () => "ok");

    await expect(failing).rejects.toThrow("boom");
    await expect(next).resolves.toBe("ok");
  });
});
