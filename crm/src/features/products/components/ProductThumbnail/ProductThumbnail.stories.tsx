import type { Meta, StoryObj } from "@storybook/react-vite";
import ProductThumbnail from "./ProductThumbnail";

// a small inline SVG, so the story needs no network or storage
const sample = `data:image/svg+xml,${encodeURIComponent(
  '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 4 3"><rect width="4" height="3" fill="#f3e3b5"/><circle cx="2" cy="1.5" r="1" fill="#e0b84f"/></svg>',
)}`;

const meta = {
  title: "Products/ProductThumbnail",
  component: ProductThumbnail,
  tags: ["autodocs"],
  args: {
    image: { url: sample, altText: "A round of cheese" },
    alt: "A round of cheese",
    size: "lg",
  },
} satisfies Meta<typeof ProductThumbnail>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Large: Story = {};
export const Small: Story = { args: { size: "sm", alt: "" } };
export const NoImage: Story = { args: { image: null, alt: "Brie" } };
export const NoImageSmall: Story = {
  args: { image: null, alt: "", size: "sm" },
};
export const BrokenImage: Story = {
  args: { image: { url: "https://invalid.test/missing.jpg", altText: null } },
};
