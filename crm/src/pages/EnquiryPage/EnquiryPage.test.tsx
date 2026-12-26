import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import {
  enquiryDetailResponse,
  enquiryReply,
} from "../../test/enquiry-fixtures";
import { mockFetch, respond, signedIn } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";

describe("EnquiryPage", () => {
  it("shows the enquiry and records a status change", async () => {
    const api = mockFetch({
      ...signedIn(),
      "GET /enquiries/e-sam": respond.json(200, enquiryDetailResponse()),
      "PATCH /enquiries/e-sam": respond.json(
        200,
        enquiryDetailResponse({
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
      "GET /enquiries/e-sam": respond.json(200, enquiryDetailResponse()),
      "PATCH /enquiries/e-sam": respond.problem(409, "conflict"),
    });
    renderRoute("/enquiries/e-sam");

    await userEvent.click(await screen.findByRole("button", { name: "Close" }));

    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent("Couldn't change the status");
    expect(alert).toHaveTextContent("conflict detail");
  });

  it("sends a reply, then shows it as Replied with the reply in its history", async () => {
    const api = mockFetch({
      ...signedIn(),
      "GET /enquiries/e-sam": respond.json(200, enquiryDetailResponse()),
      "POST /enquiries/e-sam/replies": respond.json(
        201,
        enquiryDetailResponse({
          status: "REPLIED",
          statusChangedAt: "2026-12-26T03:00:00Z",
          replies: [enquiryReply()],
        }),
      ),
    });
    renderRoute("/enquiries/e-sam");

    const field = await screen.findByLabelText("Reply to Sam Taylor");
    await userEvent.type(field, "Hi Sam,{Enter}Yes, Friday works.");
    await userEvent.click(screen.getByRole("button", { name: "Send reply" }));

    const reply = screen.getByRole("region", { name: "Reply" });
    expect(await within(reply).findByRole("status")).toHaveTextContent(
      "Reply sent to sam@example.com.",
    );
    expect(field).toHaveValue("");
    expect(
      within(screen.getByRole("region", { name: "Status" })).getByRole(
        "status",
      ),
    ).toHaveTextContent("Replied");
    expect(screen.getByRole("region", { name: "Replies" })).toHaveTextContent(
      "Robin Staff",
    );
    const [request] = api.to("POST /enquiries/e-sam/replies");
    expect(request.body).toEqual({
      body: "Hi Sam,\nYes, Friday works.",
      requestId: expect.stringMatching(
        /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/,
      ),
    });
  });

  it("keeps the text when sending fails, and retries with the same request id", async () => {
    let attempts = 0;
    const api = mockFetch({
      ...signedIn(),
      "GET /enquiries/e-sam": respond.json(200, enquiryDetailResponse()),
      "POST /enquiries/e-sam/replies": (request) =>
        ++attempts === 1
          ? respond.problem(503, "service-unavailable")(request)
          : respond.json(
              201,
              enquiryDetailResponse({
                status: "REPLIED",
                replies: [enquiryReply()],
              }),
            )(request),
    });
    renderRoute("/enquiries/e-sam");

    const field = await screen.findByLabelText("Reply to Sam Taylor");
    await userEvent.type(field, "Yes, Friday works.");
    await userEvent.click(screen.getByRole("button", { name: "Send reply" }));

    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent("Couldn't send the reply");
    expect(alert).toHaveTextContent("service-unavailable detail");
    expect(field).toHaveValue("Yes, Friday works.");

    await userEvent.click(screen.getByRole("button", { name: "Send reply" }));
    expect(
      await within(screen.getByRole("region", { name: "Reply" })).findByText(
        "Reply sent to sam@example.com.",
      ),
    ).toBeInTheDocument();
    const [first, second] = api.to("POST /enquiries/e-sam/replies");
    expect(second.body).toEqual(first.body);
  });

  it("puts the API's complaint about the text on the field", async () => {
    mockFetch({
      ...signedIn(),
      "GET /enquiries/e-sam": respond.json(200, enquiryDetailResponse()),
      "POST /enquiries/e-sam/replies": respond.problem(
        400,
        "validation-error",
        {
          errors: { body: ["must not be blank"] },
        },
      ),
    });
    renderRoute("/enquiries/e-sam");

    await userEvent.type(
      await screen.findByLabelText("Reply to Sam Taylor"),
      "Hi",
    );
    await userEvent.click(screen.getByRole("button", { name: "Send reply" }));

    expect(
      await screen.findByLabelText("Reply to Sam Taylor"),
    ).toHaveAccessibleDescription(/must not be blank/);
  });

  it("offers only Reply by email where replying isn't set up", async () => {
    mockFetch({
      ...signedIn(),
      "GET /enquiries/e-sam": respond.json(
        200,
        enquiryDetailResponse({ canReply: false }),
      ),
    });
    renderRoute("/enquiries/e-sam");

    expect(
      await screen.findByText(/Replying from the CRM isn't set up/),
    ).toBeInTheDocument();
    expect(
      screen.queryByLabelText("Reply to Sam Taylor"),
    ).not.toBeInTheDocument();
  });
});
