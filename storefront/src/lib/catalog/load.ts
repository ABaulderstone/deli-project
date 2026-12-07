import { readFile } from "node:fs/promises";
import { publicCatalogSchema, type PublicCatalog } from "./schema";

/**
 * How hard the build tries to reach the API. After a quiet spell the API's container starts from
 * zero and its database resumes, which can take 1–1.5 minutes (see "Deployment" in the root
 * CLAUDE.md), so the first attempt may well time out or get a 5xx from the ingress. These
 * defaults wait up to about 4 minutes in all.
 */
export interface RetryOptions {
  attempts: number;
  /** Per-attempt timeout. */
  timeoutMs: number;
  /** Wait before the second attempt; doubles each time, up to `maxDelayMs`. */
  initialDelayMs: number;
  maxDelayMs: number;
}

export const DEFAULT_RETRY: RetryOptions = {
  attempts: 6,
  timeoutMs: 45_000,
  initialDelayMs: 5_000,
  maxDelayMs: 30_000,
};

export interface FetchCatalogDeps {
  fetch?: typeof fetch;
  sleep?: (ms: number) => Promise<void>;
  log?: (message: string) => void;
}

const defaultSleep = (ms: number) =>
  new Promise<void>((resolve) => setTimeout(resolve, ms));

/** 4xx (other than 408/429) won't fix itself by waiting, so it fails the build at once. */
const isRetryableStatus = (status: number) =>
  status >= 500 || status === 408 || status === 429;

class FatalCatalogError extends Error {}

/**
 * Fetches and validates `GET {apiUrl}/public/catalog`, retrying through a cold start. Throws
 * (failing the build) when every attempt fails or the response doesn't match the contract.
 */
export async function fetchCatalog(
  apiUrl: string,
  retry: RetryOptions = DEFAULT_RETRY,
  {
    fetch: doFetch = fetch,
    sleep = defaultSleep,
    log = console.warn,
  }: FetchCatalogDeps = {},
): Promise<PublicCatalog> {
  const url = new URL("/public/catalog", apiUrl).toString();
  let delay = retry.initialDelayMs;
  let lastError: unknown;

  for (let attempt = 1; attempt <= retry.attempts; attempt++) {
    try {
      const response = await doFetch(url, {
        headers: { Accept: "application/json" },
        signal: AbortSignal.timeout(retry.timeoutMs),
      });
      if (response.ok) return parseCatalog(await response.json(), url);
      const problem = `${url} answered ${response.status}`;
      if (!isRetryableStatus(response.status))
        throw new FatalCatalogError(problem);
      lastError = new Error(problem);
    } catch (error) {
      if (error instanceof FatalCatalogError) throw error;
      lastError = error;
    }
    if (attempt < retry.attempts) {
      log(
        `Catalogue attempt ${attempt}/${retry.attempts} failed (${describe(lastError)}); ` +
          `the API may be starting up. Retrying in ${Math.round(delay / 1000)} s.`,
      );
      await sleep(delay);
      delay = Math.min(delay * 2, retry.maxDelayMs);
    }
  }
  throw new Error(
    `Couldn't load the catalogue from ${url} after ${retry.attempts} attempts: ${describe(lastError)}`,
    { cause: lastError },
  );
}

/** Reads a saved catalogue (fixtures/catalog.json) so the site builds without an API. */
export async function readCatalogFile(path: string): Promise<PublicCatalog> {
  return parseCatalog(JSON.parse(await readFile(path, "utf8")), path);
}

export function parseCatalog(data: unknown, source: string): PublicCatalog {
  const result = publicCatalogSchema.safeParse(data);
  if (!result.success) {
    // FatalCatalogError: a malformed response won't be fixed by retrying
    throw new FatalCatalogError(
      `The catalogue from ${source} doesn't match the contract:\n${result.error.message}`,
    );
  }
  return result.data;
}

const describe = (error: unknown) =>
  error instanceof Error ? error.message : String(error);
