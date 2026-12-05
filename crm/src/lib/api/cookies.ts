/**
 * Reads a cookie visible to this page's JavaScript. Read fresh every time (never cached): the
 * backend may issue a new value at any point, and other tabs share the same cookie jar.
 */
export const readCookie = (name: string): string | undefined => {
  const prefix = `${name}=`;
  for (const part of document.cookie.split(";")) {
    const cookie = part.trim();
    if (cookie.startsWith(prefix)) {
      return decodeURIComponent(cookie.slice(prefix.length));
    }
  }
  return undefined;
};
