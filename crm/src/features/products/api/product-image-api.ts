import { api } from "../../../lib/api/client";
import type {
  AttachImageRequest,
  CreateImageUploadRequest,
  ImageUploadResponse,
  Product,
  ProductResponse,
} from "../types";

/** Step 1: a short-lived URL to upload the file to (Blob Storage, not the API). */
export const createImageUpload = (
  productId: string,
  request: CreateImageUploadRequest,
) =>
  api.post<ImageUploadResponse>(
    `/products/${productId}/image/uploads`,
    request,
  );

/** The upload URL failed or couldn't be reached. `message` is written for staff. */
export class ImageUploadError extends Error {
  constructor(message: string, options?: { cause?: unknown }) {
    super(message, options);
    this.name = "ImageUploadError";
  }
}

/**
 * Step 2: PUT the file straight to Blob Storage. This is the one request that doesn't go through
 * `api` (lib/api/client.ts): it isn't the API, so it must carry no cookies and no CSRF token, only
 * the headers the upload response listed. A CORS rule on the storage account (Azurite's is set by
 * the backend in dev) allows it from the CRM's origin.
 */
export async function uploadToBlobStorage(
  upload: ImageUploadResponse,
  file: File,
): Promise<void> {
  let response: Response;
  try {
    response = await fetch(upload.uploadUrl, {
      method: "PUT",
      headers: upload.headers,
      body: file,
      credentials: "omit",
    });
  } catch (cause) {
    throw new ImageUploadError(
      "Couldn't reach image storage. Check your connection and try again.",
      { cause },
    );
  }
  if (!response.ok) {
    throw new ImageUploadError(
      response.status === 403
        ? "The upload link expired before the file was sent. Try again."
        : `Image storage refused the upload (${response.status}). Try again.`,
    );
  }
}

/** Step 3: the API checks and processes the upload, then returns the product with its image. */
export const attachImage = (
  productId: string,
  request: AttachImageRequest,
): Promise<Product> =>
  api.put<ProductResponse>(`/products/${productId}/image`, request);

/** Blank clears it (the storefront then uses the product name). */
export const updateImageAltText = (
  productId: string,
  altText: string,
): Promise<Product> =>
  api.patch<ProductResponse>(`/products/${productId}/image`, { altText });

export const deleteImage = (productId: string) =>
  api.delete<void>(`/products/${productId}/image`);
