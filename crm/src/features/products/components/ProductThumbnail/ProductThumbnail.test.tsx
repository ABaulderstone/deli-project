import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import ProductThumbnail from "./ProductThumbnail";

const image = { url: "https://blobs.test/product-images/a.jpg", altText: null };

describe("ProductThumbnail", () => {
  it("shows the image with its alt text", () => {
    render(<ProductThumbnail image={image} alt="A wedge of brie" size="lg" />);

    const img = screen.getByRole("img", { name: "A wedge of brie" });
    expect(img).toHaveAttribute("src", image.url);
    expect(img).toHaveAttribute("loading", "lazy");
  });

  it("shows a labelled placeholder when there's no image", () => {
    render(<ProductThumbnail image={null} alt="Brie" size="lg" />);

    expect(screen.getByRole("img", { name: "No image" })).toBeInTheDocument();
    expect(screen.getByText("No image")).toBeInTheDocument();
  });

  it("hides a decorative placeholder from screen readers", () => {
    const { container } = render(
      <ProductThumbnail image={null} alt="" size="sm" />,
    );

    expect(screen.queryByRole("img")).not.toBeInTheDocument();
    expect(container.firstChild).toHaveAttribute("aria-hidden", "true");
  });

  it("falls back to a placeholder if the image fails to load", () => {
    render(<ProductThumbnail image={image} alt="Brie" size="lg" />);

    fireEvent.error(screen.getByRole("img", { name: "Brie" }));

    expect(
      screen.getByRole("img", { name: "Image unavailable" }),
    ).toBeInTheDocument();
  });
});
