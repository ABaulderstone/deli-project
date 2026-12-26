import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import {
  enquiryDetailResponse,
  enquiryReply,
} from "../../../../test/enquiry-fixtures";
import EnquiryDetails from "./EnquiryDetails";

describe("EnquiryDetails", () => {
  it("shows the sender's details, with email and phone as links", () => {
    render(
      <EnquiryDetails
        enquiry={enquiryDetailResponse()}
        replyForm={<p>Reply form</p>}
        onChangeStatus={vi.fn()}
        saving={false}
      />,
    );

    const from = screen.getByRole("region", { name: "From" });
    expect(
      within(from).getByRole("link", { name: "sam@example.com" }),
    ).toHaveAttribute("href", "mailto:sam@example.com");
    expect(
      within(from).getByRole("link", { name: "0400 000 000" }),
    ).toHaveAttribute("href", "tel:0400 000 000");
    expect(from).toHaveTextContent("Hampers and gifts");
  });

  it("says when no phone number was given", () => {
    render(
      <EnquiryDetails
        enquiry={enquiryDetailResponse({ phone: null })}
        replyForm={<p>Reply form</p>}
        onChangeStatus={vi.fn()}
        saving={false}
      />,
    );
    expect(screen.getByRole("region", { name: "From" })).toHaveTextContent(
      "Not given",
    );
  });

  it("shows the whole message, keeping its line breaks", () => {
    render(
      <EnquiryDetails
        enquiry={enquiryDetailResponse()}
        replyForm={<p>Reply form</p>}
        onChangeStatus={vi.fn()}
        saving={false}
      />,
    );
    const message = screen.getByRole("region", { name: "Message" });
    expect(message.querySelector("p")?.textContent).toBe(
      "Could you make up a hamper for Friday?\nAround $80, mostly cheese.",
    );
  });

  it("offers a reply by email and the status changes that fit", async () => {
    const onChangeStatus = vi.fn();
    render(
      <EnquiryDetails
        enquiry={enquiryDetailResponse()}
        replyForm={<p>Reply form</p>}
        onChangeStatus={onChangeStatus}
        saving={false}
      />,
    );

    const status = screen.getByRole("region", { name: "Status" });
    expect(
      within(status).getByRole("link", { name: "Reply by email" }),
    ).toHaveAttribute(
      "href",
      "mailto:sam@example.com?subject=Re%3A%20your%20enquiry%20(Hampers%20and%20gifts)",
    );
    await userEvent.click(
      within(status).getByRole("button", { name: "Mark as replied" }),
    );
    expect(onChangeStatus).toHaveBeenCalledWith("REPLIED");
    expect(
      within(status).getByRole("button", { name: "Close" }),
    ).toBeInTheDocument();
  });

  it("disables the status buttons while saving, and shows a failure", () => {
    render(
      <EnquiryDetails
        enquiry={enquiryDetailResponse({
          status: "CLOSED",
          statusChangedAt: "2026-12-26T03:00:00Z",
        })}
        replyForm={<p>Reply form</p>}
        onChangeStatus={vi.fn()}
        saving
        error="Network error"
      />,
    );

    expect(screen.getByRole("button", { name: "Reopen" })).toBeDisabled();
    expect(screen.getByRole("status")).toHaveTextContent(/Closed\s*since/);
    expect(screen.getByRole("alert")).toHaveTextContent("Network error");
  });

  it("shows the reply form where replying is set up, and no history yet", () => {
    render(
      <EnquiryDetails
        enquiry={enquiryDetailResponse()}
        replyForm={<p>Reply form</p>}
        onChangeStatus={vi.fn()}
        saving={false}
      />,
    );

    expect(screen.getByRole("region", { name: "Reply" })).toHaveTextContent(
      "Reply form",
    );
    expect(
      screen.queryByRole("region", { name: "Replies" }),
    ).not.toBeInTheDocument();
  });

  it("points at Reply by email where replying isn't set up", () => {
    render(
      <EnquiryDetails
        enquiry={enquiryDetailResponse({ canReply: false })}
        replyForm={<p>Reply form</p>}
        onChangeStatus={vi.fn()}
        saving={false}
      />,
    );

    const reply = screen.getByRole("region", { name: "Reply" });
    expect(reply).toHaveTextContent(
      "Replying from the CRM isn't set up on this site. Use Reply by email.",
    );
    expect(reply).not.toHaveTextContent("Reply form");
    expect(
      screen.getByRole("link", { name: "Reply by email" }),
    ).toBeInTheDocument();
  });

  it("shows the replies sent from the CRM", () => {
    render(
      <EnquiryDetails
        enquiry={enquiryDetailResponse({
          status: "REPLIED",
          replies: [enquiryReply()],
        })}
        replyForm={<p>Reply form</p>}
        onChangeStatus={vi.fn()}
        saving={false}
      />,
    );

    const replies = screen.getByRole("region", { name: "Replies" });
    expect(within(replies).getAllByRole("listitem")).toHaveLength(1);
    expect(replies).toHaveTextContent("Robin Staff");
  });
});
