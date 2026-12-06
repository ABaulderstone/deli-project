import { cleanup } from "@testing-library/react";
import { afterEach, beforeEach, vi } from "vitest";
import "@testing-library/jest-dom/vitest";

/**
 * jsdom has <dialog> but not showModal()/close(). This minimal stand-in lets component and page
 * tests open and close Modal (toggling `open` and firing "close" like a browser). It does NOT model
 * focus trapping, Escape or backdrop clicks: those are covered in Playwright.
 */
if (
  typeof HTMLDialogElement !== "undefined" &&
  !HTMLDialogElement.prototype.showModal
) {
  HTMLDialogElement.prototype.showModal = function showModal(
    this: HTMLDialogElement,
  ) {
    this.open = true;
  };
  HTMLDialogElement.prototype.close = function close(this: HTMLDialogElement) {
    if (!this.open) return;
    this.open = false;
    this.dispatchEvent(new Event("close"));
  };
}

/** jsdom has no object URLs; the image upload dialog uses one for its preview. */
if (typeof URL.createObjectURL !== "function") {
  let next = 0;
  URL.createObjectURL = () => `blob:preview-${++next}`;
  URL.revokeObjectURL = () => {};
}

beforeEach(() => {
  // the API client reads this before every write; real browsers get it from GET /auth/csrf
  document.cookie = "XSRF-TOKEN=test-csrf-token; path=/";
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
  localStorage.clear(); // the client's last-refresh marker
});
