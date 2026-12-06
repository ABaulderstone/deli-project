import { zodResolver } from "@hookform/resolvers/zod";
import type { Meta, StoryObj } from "@storybook/react-vite";
import { useForm } from "react-hook-form";
import {
  categoryResponse,
  productResponse,
} from "../../../../test/product-fixtures";
import { productToDetailsValues } from "../../api/product-mappers";
import ProductDetailsForm from "./ProductDetailsForm";
import { productDetailsSchema, type ProductDetailsValues } from "./schema";

const categories = [
  categoryResponse(),
  categoryResponse({ id: "c-olives", name: "Olives", active: false }),
];

/** Owns useForm, as EditProductDetails does. Edit a field to enable Save. */
function Wrapper({ status }: { status?: string }) {
  const defaults = productToDetailsValues(
    productResponse({ description: "Soft cow's milk cheese from Meaux." }),
  );
  const methods = useForm<ProductDetailsValues>({
    resolver: zodResolver(productDetailsSchema),
    defaultValues: defaults,
  });
  return (
    <div className="max-w-3xl">
      <ProductDetailsForm
        methods={methods}
        categories={categories}
        onSubmit={() => {}}
        onReset={() => methods.reset(defaults)}
        status={status}
      />
    </div>
  );
}

const meta = {
  title: "Products/ProductDetailsForm",
  component: Wrapper,
} satisfies Meta<typeof Wrapper>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

export const JustSaved: Story = { args: { status: "Changes saved." } };
