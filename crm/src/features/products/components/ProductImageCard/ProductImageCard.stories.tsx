import type { Meta, StoryObj } from "@storybook/react-vite";
import { fn } from "storybook/test";
import { productResponse } from "../../../../test/product-fixtures";
import ProductImageCard from "./ProductImageCard";

const sample = `data:image/svg+xml,${encodeURIComponent(
  '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 4 3"><rect width="4" height="3" fill="#f3e3b5"/><circle cx="2" cy="1.5" r="1" fill="#e0b84f"/></svg>',
)}`;

const meta = {
  title: "Products/ProductImageCard",
  component: ProductImageCard,
  tags: ["autodocs"],
  args: {
    product: productResponse({
      image: { url: sample, altText: "A round of brie on a board" },
    }),
    onUpload: fn(),
    onEditAltText: fn(),
    onRemove: fn(),
  },
} satisfies Meta<typeof ProductImageCard>;

export default meta;
type Story = StoryObj<typeof meta>;

export const WithImage: Story = {};
export const WithoutAltText: Story = {
  args: { product: productResponse({ image: { url: sample, altText: null } }) },
};
export const NoImage: Story = { args: { product: productResponse() } };
