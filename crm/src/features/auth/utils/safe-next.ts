/**
 * The page to go to after signing in, from `?next=`. Only same-app paths are allowed: anything
 * else (absolute URLs, protocol-relative `//evil.com`, `/\evil.com`, `javascript:`) falls back to
 * the dashboard, so a crafted login link can't send someone to another site (open redirect).
 */
export const safeNext = (next: string | null | undefined): string => {
  if (!next || !next.startsWith("/")) return "/";
  if (next.startsWith("//") || next.startsWith("/\\")) return "/";
  if (next === "/login" || next.startsWith("/login?")) return "/";
  return next;
};
