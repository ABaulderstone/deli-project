/**
 * Cloudflare Turnstile, checked server-side. Dev uses Cloudflare's always-pass test secret
 * (`1x0000000000000000000000000000000AA`), so no account is needed locally.
 */
const VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";

export type VerifyTurnstile = (
  token: string,
  remoteIp: string | null,
) => Promise<boolean>;

export function turnstileVerifier(
  secret: string,
  fetchImpl: typeof fetch = fetch,
): VerifyTurnstile {
  return async (token, remoteIp) => {
    if (!token) return false;
    const form = new URLSearchParams({ secret, response: token });
    if (remoteIp) form.set("remoteip", remoteIp);
    const response = await fetchImpl(VERIFY_URL, {
      method: "POST",
      body: form,
      signal: AbortSignal.timeout(10_000),
    });
    if (!response.ok) throw new Error(`Turnstile answered ${response.status}`);
    const result = (await response.json()) as { success?: boolean };
    return result.success === true;
  };
}
