import { render, screen, within } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import { enquiryResponse } from "../../../../test/enquiry-fixtures";
import EnquiryList from "./EnquiryList";

describe("EnquiryList", () => {
  it("links each enquiry by name, with its type, first line and status", () => {
    render(
      <MemoryRouter>
        <EnquiryList
          enquiries={[
            enquiryResponse(),
            enquiryResponse({
              id: "e-jo",
              name: "Jo",
              type: "Wholesale",
              message: "Do you deliver?",
              status: "REPLIED",
            }),
          ]}
        />
      </MemoryRouter>,
    );

    const rows = within(
      screen.getByRole("list", { name: "Enquiries" }),
    ).getAllByRole("listitem");
    expect(rows).toHaveLength(2);
    expect(
      within(rows[0]).getByRole("link", { name: "Sam Taylor" }),
    ).toHaveAttribute("href", "/enquiries/e-sam");
    expect(rows[0]).toHaveTextContent("Hampers and gifts");
    expect(rows[0]).toHaveTextContent("Could you make up a hamper for Friday?");
    expect(rows[0]).not.toHaveTextContent("mostly cheese");
    expect(rows[0]).toHaveTextContent("New");
    expect(rows[1]).toHaveTextContent("Replied");
  });
});
