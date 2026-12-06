import { describe, expect, it } from "vitest";
import { ApiError } from "../../../lib/api/api-error";
import {
  checkImageFile,
  formatBytes,
  imageErrorMessage,
  MAX_IMAGE_BYTES,
} from "./images";

const fileOf = (type: string, size: number, name = "photo") =>
  new File([new Uint8Array(size)], name, { type });

describe("checkImageFile", () => {
  it("accepts JPEG, PNG and WebP within the limit", () => {
    expect(checkImageFile(fileOf("image/jpeg", 1000))).toBeNull();
    expect(checkImageFile(fileOf("image/png", 1000))).toBeNull();
    expect(checkImageFile(fileOf("image/webp", MAX_IMAGE_BYTES))).toBeNull();
  });

  it("refuses other types", () => {
    expect(checkImageFile(fileOf("image/gif", 10))).toBe(
      "Choose a JPEG, PNG or WebP image.",
    );
    expect(checkImageFile(fileOf("application/pdf", 10))).toBe(
      "Choose a JPEG, PNG or WebP image.",
    );
  });

  it("explains HEIC, which iPhones use by default", () => {
    expect(checkImageFile(fileOf("image/heic", 10))).toMatch(/HEIC photos/);
  });

  it("refuses files over the limit, saying how big they are", () => {
    expect(checkImageFile(fileOf("image/jpeg", MAX_IMAGE_BYTES + 1))).toBe(
      "This file is 20.0 MB. The most allowed is 20.0 MB.",
    );
  });

  it("refuses empty files", () => {
    expect(checkImageFile(fileOf("image/png", 0))).toBe("This file is empty.");
  });
});

describe("formatBytes", () => {
  it("uses KB below a megabyte and MB above", () => {
    expect(formatBytes(830 * 1024)).toBe("830 KB");
    expect(formatBytes(2.4 * 1024 * 1024)).toBe("2.4 MB");
    expect(formatBytes(10)).toBe("1 KB");
  });
});

describe("imageErrorMessage", () => {
  it("prefers the API's upload problem, as a sentence", () => {
    const error = new ApiError({
      status: 400,
      type: "validation-error",
      title: "Validation failed",
      detail: "One or more fields are invalid",
      fieldErrors: {
        uploadId: ["the image is 36.2 megapixels; the most allowed is 25.0"],
      },
    });

    expect(imageErrorMessage(error)).toBe(
      "The image is 36.2 megapixels; the most allowed is 25.0.",
    );
  });

  it("falls back to the error's own message", () => {
    expect(imageErrorMessage(new Error("Couldn't reach image storage."))).toBe(
      "Couldn't reach image storage.",
    );
  });
});
