import { zodResolver } from "@hookform/resolvers/zod";
import type { Meta, StoryObj } from "@storybook/react-vite";
import { useForm } from "react-hook-form";
import type { Category } from "../../../categories/types";
import ProductForm from "./ProductForm";
import {
  emptyVariant,
  productFormDefaults,
  productFormSchema,
  type ProductFormValues,
} from "./schema";

const categories: Category[] = [
  {
    id: "c-cheese",
    name: "Cheese",
    slug: "cheese",
    sortOrder: 0,
    active: true,
    createdAt: "2026-12-01T09:00:00Z",
  },
  {
    id: "c-olives",
    name: "Olives",
    slug: "olives",
    sortOrder: 1,
    active: false,
    createdAt: "2026-12-01T09:00:00Z",
  },
];

/** Owns useForm, as the page does. */
function Wrapper({ defaults }: { defaults: ProductFormValues }) {
  const methods = useForm<ProductFormValues>({
    resolver: zodResolver(productFormSchema),
    defaultValues: defaults,
  });
  return (
    <ProductForm
      methods={methods}
      categories={categories}
      onSubmit={() => {}}
      onCancel={() => {}}
    />
  );
}

const meta = {
  title: "Products/ProductForm",
  component: Wrapper,
  args: { defaults: productFormDefaults },
} satisfies Meta<typeof Wrapper>;

export default meta;
type Story = StoryObj<typeof meta>;

export const SingleSize: Story = {};

export const SeveralSizes: Story = {
  args: {
    defaults: {
      ...productFormDefaults,
      name: "Prosciutto di Parma",
      categoryId: "c-cheese",
      hasVariants: true,
      variants: [
        {
          ...emptyVariant,
          label: "100 g",
          unitSize: "100",
          unitSizeUom: "G",
          price: "6.50",
          wholesalePrice: "3.90",
        },
        {
          ...emptyVariant,
          label: "Whole leg",
          price: "180.00",
          wholesalePrice: "190.00",
        },
      ],
    },
  },
};
