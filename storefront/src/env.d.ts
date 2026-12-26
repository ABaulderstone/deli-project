interface ImportMetaEnv {
  /** Build time only: the API's base URL, e.g. http://localhost:8080. */
  readonly CATALOG_API_URL?: string;
  /** Build time only: "1" builds from fixtures/catalog.json instead of the API. */
  readonly CATALOG_FIXTURE?: string;
  /**
   * Cloudflare Turnstile's site key for the contact form (public: it ends up in the page).
   * Unset in a deploy, the form stays unconnected; dev and fixture builds fall back to
   * Cloudflare's always-pass test key.
   */
  readonly PUBLIC_TURNSTILE_SITE_KEY?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
