import { ApiError } from "../../../lib/api/api-error";

/** What the API accepts. It reads the real type from the file itself, so this is a first check. */
export const ACCEPTED_IMAGE_TYPES = ["image/jpeg", "image/png", "image/webp"];
/** The API's upload limit (`app.images.max-upload-bytes`); the upload response confirms it. */
export const MAX_IMAGE_BYTES = 20 * 1024 * 1024;

/** "2.4 MB", "830 KB" */
export function formatBytes(bytes: number): string {
  if (bytes >= 1024 * 1024) return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  return `${Math.max(1, Math.round(bytes / 1024))} KB`;
}

/** Why a chosen file can't be uploaded, or null if it looks fine. */
export function checkImageFile(file: File): string | null {
  if (file.type === "image/heic" || file.type === "image/heif") {
    return "HEIC photos aren't supported. Choose a JPEG, PNG or WebP instead (on an iPhone, Settings › Camera › Formats › Most Compatible).";
  }
  if (!ACCEPTED_IMAGE_TYPES.includes(file.type)) {
    return "Choose a JPEG, PNG or WebP image.";
  }
  if (file.size > MAX_IMAGE_BYTES) {
    return `This file is ${formatBytes(file.size)}. The most allowed is ${formatBytes(MAX_IMAGE_BYTES)}.`;
  }
  if (file.size === 0) {
    return "This file is empty.";
  }
  return null;
}

const sentence = (message: string) => {
  const text = message.charAt(0).toUpperCase() + message.slice(1);
  return /[.!?]$/.test(text) ? text : `${text}.`;
};

/**
 * A message staff can act on. The API reports upload problems on a field (`uploadId`: "the image
 * is 36.2 megapixels; the most allowed is 25.0"), which is more useful than the generic detail.
 */
export function imageErrorMessage(error: Error): string {
  if (error instanceof ApiError && error.fieldErrors) {
    const messages = [
      "uploadId",
      "contentType",
      "sizeBytes",
      "altText",
    ].flatMap((field) => error.fieldErrors?.[field] ?? []);
    if (messages.length > 0) return messages.map(sentence).join(" ");
  }
  return error.message;
}
