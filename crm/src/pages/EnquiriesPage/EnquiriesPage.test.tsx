import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { enquiryPage, enquiryResponse } from "../../test/enquiry-fixtures";
import { mockFetch, respond, signedIn } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";

describe("EnquiriesPage", () => {
  it("opens on new enquiries, newest first as the API sends them", async () => {
    const api = mockFetch({
      ...signedIn(),
      "GET /enquiries": respond.json(
        200,
        enquiryPage([
          enquiryResponse(),
          enquiryResponse({ id: "e-jo", name: "Jo" }),
        ]),
      ),
    });
    renderRoute("/enquiries");

    const list = await screen.findByRole("list", { name: "Enquiries" });
    expect(within(list).getAllByRole("listitem")).toHaveLength(2);
    expect(screen.getByRole("status")).toHaveTextContent("2 enquiries");
    expect(screen.getByRole("radio", { name: "New" })).toBeChecked();
    expect(api.to("GET /enquiries")[0].query.toString()).toBe(
      "status=NEW&page=1&size=20",
    );
  });

  it("filters by status through the URL", async () => {
    const api = mockFetch({
      ...signedIn(),
      "GET /enquiries": respond.json(200, enquiryPage([enquiryResponse()])),
    });
    renderRoute("/enquiries");
    await screen.findByRole("list", { name: "Enquiries" });

    await userEvent.click(screen.getByRole("radio", { name: "All" }));

    await screen.findByRole("radio", { name: "All", checked: true });
    expect(api.to("GET /enquiries").at(-1)?.query.get("status")).toBeNull();
  });

  it("says when there are no new enquiries", async () => {
    mockFetch({
      ...signedIn(),
      "GET /enquiries": respond.json(200, enquiryPage([])),
    });
    renderRoute("/enquiries");

    expect(await screen.findByText(/No new enquiries/)).toBeInTheDocument();
  });

  it("offers a retry when the list can't load", async () => {
    mockFetch({
      ...signedIn(),
      "GET /enquiries": respond.problem(500, "http-error"),
    });
    renderRoute("/enquiries?status=all");

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Couldn't load enquiries",
    );
    expect(screen.getByRole("button", { name: "Try again" })).toBeEnabled();
  });
});
