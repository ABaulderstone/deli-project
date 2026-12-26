import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import TextArea from "./TextArea";

describe("TextArea", () => {
  it("is labelled by its label and defaults to 4 rows", () => {
    render(<TextArea label="Description" />);

    expect(screen.getByLabelText("Description")).toHaveAttribute("rows", "4");
  });

  it("is marked invalid and described by the error message", () => {
    render(<TextArea label="Description" error="Too long" />);

    const textArea = screen.getByLabelText("Description");
    expect(textArea).toHaveAttribute("aria-invalid", "true");
    expect(textArea).toHaveAccessibleDescription("Too long");
  });

  it("is described by its hint and its error", () => {
    render(
      <TextArea label="Reply" hint="12 of 4000 characters" error="Required" />,
    );

    expect(screen.getByLabelText("Reply")).toHaveAccessibleDescription(
      "12 of 4000 characters Required",
    );
  });
});
