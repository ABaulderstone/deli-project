import { render, screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { enquiryReply } from "../../../../test/enquiry-fixtures";
import EnquiryReplies from "./EnquiryReplies";

describe("EnquiryReplies", () => {
  it("lists who replied, when, and what they wrote", () => {
    render(
      <EnquiryReplies
        replies={[
          enquiryReply(),
          enquiryReply({
            id: "r-2",
            body: "All packed.",
            sentBy: { id: "u-2", name: "Alex" },
          }),
        ]}
      />,
    );

    const items = within(
      screen.getByRole("list", { name: "Replies" }),
    ).getAllByRole("listitem");
    expect(items).toHaveLength(2);
    expect(items[0]).toHaveTextContent("Robin Staff");
    expect(items[0].querySelector("time")).toHaveAttribute(
      "dateTime",
      "2026-12-26T03:00:00Z",
    );
    expect(items[0].querySelector("p:last-child")?.textContent).toBe(
      "Hi Sam,\nYes, we can have it ready Friday morning.",
    );
    expect(items[1]).toHaveTextContent("Alex");
  });
});
