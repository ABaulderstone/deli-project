import { afterEach, describe, expect, it, vi } from "vitest";
import type { ImageUploadResponse } from "../types";
import { ImageUploadError, uploadToBlobStorage } from "./product-image-api";

const upload: ImageUploadResponse = {
  uploadId: "u-1",
  uploadUrl: "https://blobs.test/uploads/p-brie/u-1?sig=abc",
  expiresAt: "2026-12-06T10:10:00Z",
  headers: { "x-ms-blob-type": "BlockBlob", "Content-Type": "image/jpeg" },
  maxBytes: 20971520,
};
const file = new File(["jpeg bytes"], "brie.jpg", { type: "image/jpeg" });

describe("uploadToBlobStorage", () => {
  afterEach(() => vi.unstubAllGlobals());

  it("PUTs the file with only the listed headers, and no cookies", async () => {
    const fetchMock = vi.fn(async () => new Response(null, { status: 201 }));
    vi.stubGlobal("fetch", fetchMock);

    await uploadToBlobStorage(upload, file);

    expect(fetchMock).toHaveBeenCalledWith(upload.uploadUrl, {
      method: "PUT",
      headers: upload.headers,
      body: file,
      credentials: "omit",
    });
  });

  it("says when the link expired", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn(async () => new Response(null, { status: 403 })),
    );

    await expect(uploadToBlobStorage(upload, file)).rejects.toThrow(
      "The upload link expired before the file was sent. Try again.",
    );
  });

  it("says when storage can't be reached (offline, or blocked by CORS)", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn(async () => {
        throw new TypeError("Failed to fetch");
      }),
    );

    await expect(uploadToBlobStorage(upload, file)).rejects.toBeInstanceOf(
      ImageUploadError,
    );
  });
});
