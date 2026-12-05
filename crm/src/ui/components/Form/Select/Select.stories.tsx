import type { Meta, StoryObj } from "@storybook/react-vite";
import Select from "./Select";

const options = (
  <>
    <option value="">Choose a category</option>
    <option value="cheese">Cheese</option>
    <option value="olives">Olives</option>
    <option value="charcuterie">Charcuterie</option>
  </>
);

const meta = {
  title: "UI/Select",
  component: Select,
  tags: ["autodocs"],
  decorators: [
    (Story) => (
      <div className="max-w-sm">
        <Story />
      </div>
    ),
  ],
  args: {
    label: "Category",
    children: options,
  },
} satisfies Meta<typeof Select>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};

export const WithError: Story = {
  args: { error: "Please choose a category" },
};

export const Disabled: Story = {
  args: { disabled: true },
};
