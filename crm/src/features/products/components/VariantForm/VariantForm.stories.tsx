import { zodResolver } from "@hookform/resolvers/zod";
import type { Meta, StoryObj } from "@storybook/react-vite";
import { useForm } from "react-hook-form";
import VariantForm from "./VariantForm";
import {
  variantDialogDefaults,
  variantDialogSchema,
  type VariantDialogValues,
} from "./schema";

/** Owns useForm, as the dialog containers do. Shown at dialog width. */
function Wrapper({
  mode,
  defaults,
  lastActive,
}: {
  mode: "add" | "edit";
  defaults: VariantDialogValues;
  lastActive?: boolean;
}) {
  const methods = useForm<VariantDialogValues>({
    resolver: zodResolver(variantDialogSchema(["Whole wheel"])),
    defaultValues: defaults,
  });
  return (
    <div className="max-w-lg">
      <VariantForm
        mode={mode}
        methods={methods}
        lastActive={lastActive}
        onSubmit={() => {}}
        onCancel={() => {}}
      />
    </div>
  );
}

const meta = {
  title: "Products/VariantForm",
  component: Wrapper,
  args: { mode: "add", defaults: variantDialogDefaults },
} satisfies Meta<typeof Wrapper>;

export default meta;
type Story = StoryObj<typeof meta>;

/** Try "whole wheel" as the label: another variant already has it. */
export const Add: Story = {};

export const Edit: Story = {
  args: {
    mode: "edit",
    defaults: {
      label: "200 g",
      unitSize: "200.00",
      unitSizeUom: "G",
      price: "10.00",
      wholesalePrice: "6.00",
      active: true,
    },
  },
};

export const EditLastActive: Story = {
  args: { ...Edit.args, mode: "edit", lastActive: true },
};
