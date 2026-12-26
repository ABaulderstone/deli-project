import { describe, expect, it } from "vitest";
import {
  DEFAULT_ENQUIRY_PARAMS,
  parseEnquiryParams,
  toEnquiryApiQuery,
  toEnquirySearchParams,
} from "./list-params";

describe("parseEnquiryParams", () => {
  it("opens on new enquiries, page 1", () => {
    expect(parseEnquiryParams(new URLSearchParams())).toEqual(
      DEFAULT_ENQUIRY_PARAMS,
    );
  });

  it("reads the status and page", () => {
    expect(
      parseEnquiryParams(new URLSearchParams("status=closed&page=3")),
    ).toEqual({ status: "closed", page: 3 });
  });

  it("falls back to the defaults for an unknown status or a bad page", () => {
    expect(
      parseEnquiryParams(new URLSearchParams("status=NEW&page=-2")),
    ).toEqual({ status: "new", page: 1 });
    expect(parseEnquiryParams(new URLSearchParams("page=1.5")).page).toBe(1);
  });
});

describe("toEnquirySearchParams", () => {
  it("leaves the defaults out, so the inbox is a plain URL", () => {
    expect(toEnquirySearchParams(DEFAULT_ENQUIRY_PARAMS).toString()).toBe("");
  });

  it("round-trips through the parser", () => {
    const params = { status: "all", page: 2 } as const;
    expect(parseEnquiryParams(toEnquirySearchParams(params))).toEqual(params);
  });
});

describe("toEnquiryApiQuery", () => {
  it("sends the status in the API's case, with the page and size", () => {
    expect(toEnquiryApiQuery({ status: "replied", page: 2 })).toBe(
      "status=REPLIED&page=2&size=20",
    );
  });

  it("sends no status for all", () => {
    expect(toEnquiryApiQuery({ status: "all", page: 1 })).toBe(
      "page=1&size=20",
    );
  });
});
