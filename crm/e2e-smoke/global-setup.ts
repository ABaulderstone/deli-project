import { API_URL } from "../playwright.smoke.config";

/** Fail fast, with instructions, if the backend isn't running. */
export default async function globalSetup() {
  try {
    const response = await fetch(`${API_URL}/auth/csrf`);
    if (response.status !== 204) {
      throw new Error(`GET /auth/csrf answered ${response.status}`);
    }
  } catch (error) {
    throw new Error(
      `The backend isn't reachable at ${API_URL} (${String(error)}).\n` +
        "Start it first: in backend/, run `make up` then `make run`.",
      { cause: error },
    );
  }
}
