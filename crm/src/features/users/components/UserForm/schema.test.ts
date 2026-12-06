import { describe, expect, it } from "vitest";
import { userFormDefaults, userFormSchema } from "./schema";

const valid = { ...userFormDefaults, name: "Sam", email: "sam@deli.dev" };

const errorsFor = (values: object) => {
  const result = userFormSchema.safeParse(values);
  return result.success
    ? {}
    : Object.fromEntries(
        result.error.issues.map((i) => [i.path.join("."), i.message]),
      );
};

describe("userFormSchema: recovery email", () => {
  it("is optional", () => {
    expect(errorsFor(valid)).toEqual({});
  });

  it("accepts a different address, trimmed", () => {
    const result = userFormSchema.parse({
      ...valid,
      recoveryEmail: " sam@home.example ",
    });
    expect(result.recoveryEmail).toBe("sam@home.example");
  });

  it("must be a valid email address", () => {
    expect(errorsFor({ ...valid, recoveryEmail: "nope" })).toEqual({
      recoveryEmail: "Enter a valid email address",
    });
  });

  it("can't be the sign-in email, ignoring case", () => {
    expect(errorsFor({ ...valid, recoveryEmail: "SAM@deli.dev" })).toEqual({
      recoveryEmail: "Use a different address from the sign-in email",
    });
  });
});
