import type { Meta, StoryObj } from "@storybook/react-vite";
import Input from "./Input";

const meta = {
  title: "UI/Input",
  component: Input,
  tags: ["autodocs"],
  decorators: [
    (Story) => (
      <div className="max-w-sm">
        <Story />
      </div>
    ),
  ],
  args: {
    label: "Title",
  },
} satisfies Meta<typeof Input>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

export const WithPlaceholder: Story = {
  args: { placeholder: "e.g. Kalamata olives" },
};

export const WithError: Story = {
  args: { error: "Title is required" },
};

export const Disabled: Story = {
  args: { disabled: true, defaultValue: "Can't edit this" },
};

export const DateTime: Story = {
  args: { label: "Available from", type: "datetime-local" },
};

export const WithHint: Story = {
  args: { label: "Slug", hint: "Leave blank to generate it from the name" },
};
