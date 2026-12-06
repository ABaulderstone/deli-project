import type { Meta, StoryObj } from "@storybook/react-vite";
import { fn } from "storybook/test";
import { variantResponse } from "../../../../test/product-fixtures";
import VariantTable from "./VariantTable";

const meta = {
  title: "Products/VariantTable",
  component: VariantTable,
  args: {
    onEdit: fn(),
    onDelete: fn(),
    onReorder: fn(),
    variants: [
      variantResponse({
        id: "v1",
        label: "200 g",
        unitSize: "200.00",
        unitSizeUom: "G",
        price: "10.00",
        wholesalePrice: "6.00",
      }),
      variantResponse({
        id: "v2",
        label: "500 g",
        unitSize: "500.00",
        unitSizeUom: "G",
        price: "22.00",
        wholesalePrice: "23.00",
      }),
      variantResponse({ id: "v3", label: "Whole wheel", active: false }),
    ],
  },
} satisfies Meta<typeof VariantTable>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

export const Single: Story = {
  args: { variants: [variantResponse()] },
};
