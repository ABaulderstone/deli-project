import type { Meta, StoryObj } from "@storybook/react-vite";
import TextArea from "./TextArea";

const meta = {
  title: "UI/TextArea",
  component: TextArea,
  tags: ["autodocs"],
  decorators: [
    (Story) => (
      <div className="max-w-sm">
        <Story />
      </div>
    ),
  ],
  args: {
    label: "Description",
  },
} satisfies Meta<typeof TextArea>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

export const WithPlaceholder: Story = {
  args: { placeholder: "Tasting notes, origin, serving suggestions" },
};

export const WithError: Story = {
  args: {
    defaultValue: "Too long...",
    error: "Description must be 5000 characters or fewer",
  },
};

export const Disabled: Story = {
  args: { disabled: true, defaultValue: "Can't edit this" },
};

export const WithHint: Story = {
  args: { defaultValue: "Hi Sam,", hint: "7 of 4000 characters" },
};
