import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { enquiryResponse } from "../../test/enquiry-fixtures";
import { mockFetch, respond, signedIn } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";

describe("EnquiryPage", () => {
  it("shows the enquiry and records a status change", async () => {
    const api = mockFetch({
      ...signedIn(),
      "GET /enquiries/e-sam": respond.json(200, enquiryResponse()),
      "PATCH /enquiries/e-sam": respond.json(
        200,
        enquiryResponse({
          status: "REPLIED",
          statusChangedAt: "2026-12-26T03:00:00Z",
        }),
      ),
    });
    renderRoute("/enquiries/e-sam");

    expect(
      await screen.findByRole("heading", {
        level: 1,
        name: "Enquiry from Sam Taylor",
      }),
    ).toBeInTheDocument();
    await userEvent.click(
      screen.getByRole("button", { name: "Mark as replied" }),
    );

    const status = screen.getByRole("region", { name: "Status" });
    expect(await within(status).findByRole("status")).toHaveTextContent(
      "Replied",
    );
    expect(api.to("PATCH /enquiries/e-sam")[0].body).toEqual({
      status: "REPLIED",
    });
    expect(
      within(status).getByRole("button", { name: "Close" }),
    ).toBeInTheDocument();
  });

  it("says when the enquiry doesn't exist", async () => {
    mockFetch({
      ...signedIn(),
      "GET /enquiries/e-gone": respond.problem(404, "not-found"),
    });
    renderRoute("/enquiries/e-gone");

    expect(
      await screen.findByRole("heading", {
        level: 1,
        name: "Enquiry not found",
      }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("link", { name: "Back to enquiries" }),
    ).toHaveAttribute("href", "/enquiries");
  });

  it("shows why a status change failed", async () => {
    mockFetch({
      ...signedIn(),
      "GET /enquiries/e-sam": respond.json(200, enquiryResponse()),
      "PATCH /enquiries/e-sam": respond.problem(409, "conflict"),
    });
    renderRoute("/enquiries/e-sam");

    await userEvent.click(await screen.findByRole("button", { name: "Close" }));

    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent("Couldn't change the status");
    expect(alert).toHaveTextContent("conflict detail");
  });
});
