interface ImportMetaEnv {
  /** Build time only: the API's base URL, e.g. http://localhost:8080. */
  readonly CATALOG_API_URL?: string;
  /** Build time only: "1" builds from fixtures/catalog.json instead of the API. */
  readonly CATALOG_FIXTURE?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
