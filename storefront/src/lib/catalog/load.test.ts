import { describe, expect, it, vi } from "vitest";
import { fileURLToPath } from "node:url";
import { fetchCatalog, readCatalogFile, type RetryOptions } from "./load";

const RETRY: RetryOptions = {
  attempts: 3,
  timeoutMs: 1_000,
  initialDelayMs: 10,
  maxDelayMs: 15,
};

const catalog = {
  categories: [
    {
      name: "Cheese",
      slug: "cheese",
      sortOrder: 0,
      products: [
        {
          name: "Brie",
          slug: "brie",
          description: null,
          sortOrder: 0,
          variants: [
            {
              label: "200 g",
              unitSize: "200.00",
              unitSizeUom: "G",
              sortOrder: 0,
            },
          ],
          images: [],
        },
      ],
    },
  ],
  hours: [{ day: "MONDAY", opens: "08:00", closes: "18:00" }],
  banner: null,
};

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });

const setup = (...responses: (Response | Error)[]) => {
  const fetch = vi.fn<typeof globalThis.fetch>();
  for (const response of responses) {
    if (response instanceof Error) fetch.mockRejectedValueOnce(response);
    else fetch.mockResolvedValueOnce(response);
  }
  const sleep = vi.fn(async () => {});
  const log = vi.fn();
  return { fetch, sleep, log };
};

describe("fetchCatalog", () => {
  it("reads /public/catalog from the API", async () => {
    const deps = setup(json(catalog));

    await expect(
      fetchCatalog("https://api.deli.test", RETRY, deps),
    ).resolves.toEqual(catalog);
    expect(deps.fetch).toHaveBeenCalledWith(
      "https://api.deli.test/public/catalog",
      expect.objectContaining({ headers: { Accept: "application/json" } }),
    );
  });

  it("retries through a cold start, waiting longer each time", async () => {
    const deps = setup(
      new TypeError("fetch failed"),
      json({}, 503),
      json(catalog),
    );

    await expect(
      fetchCatalog("https://api.deli.test", RETRY, deps),
    ).resolves.toEqual(catalog);
    expect(deps.fetch).toHaveBeenCalledTimes(3);
    expect(deps.sleep.mock.calls).toEqual([[10], [15]]);
    expect(deps.log).toHaveBeenCalledTimes(2);
  });

  it("fails the build when every attempt fails", async () => {
    const deps = setup(json({}, 502), json({}, 502), json({}, 502));

    await expect(
      fetchCatalog("https://api.deli.test", RETRY, deps),
    ).rejects.toThrow(/after 3 attempts: .* answered 502/);
    expect(deps.sleep).toHaveBeenCalledTimes(2);
  });

  it("fails at once on a client error, which waiting won't fix", async () => {
    const deps = setup(json({}, 404));

    await expect(
      fetchCatalog("https://api.deli.test", RETRY, deps),
    ).rejects.toThrow(/answered 404/);
    expect(deps.fetch).toHaveBeenCalledTimes(1);
  });

  it("fails at once when the response doesn't match the contract", async () => {
    const deps = setup(json({ categories: [{ name: "Cheese" }] }));

    await expect(
      fetchCatalog("https://api.deli.test", RETRY, deps),
    ).rejects.toThrow(/doesn't match the contract/);
    expect(deps.fetch).toHaveBeenCalledTimes(1);
  });

  it("fails when an opening time isn't HH:mm", async () => {
    const deps = setup(
      json({
        ...catalog,
        hours: [{ day: "MONDAY", opens: "8am", closes: "18:00" }],
      }),
    );

    await expect(
      fetchCatalog("https://api.deli.test", RETRY, deps),
    ).rejects.toThrow(/doesn't match the contract/);
  });

  it("drops fields it doesn't know, so nothing unexpected reaches a page", async () => {
    const withExtra = structuredClone(catalog) as typeof catalog &
      Record<string, unknown>;
    const variant = withExtra.categories[0].products[0].variants[0] as Record<
      string,
      unknown
    >;
    variant.wholesalePrice = "9876.54";

    const result = await fetchCatalog(
      "https://api.deli.test",
      RETRY,
      setup(json(withExtra)),
    );

    expect(JSON.stringify(result)).not.toContain("9876.54");
  });
});

describe("readCatalogFile", () => {
  it("accepts the committed fixture", async () => {
    const path = fileURLToPath(
      new URL("../../../fixtures/catalog.json", import.meta.url),
    );
    const fixture = await readCatalogFile(path);
    expect(fixture.categories.length).toBeGreaterThan(1);
  });
});
