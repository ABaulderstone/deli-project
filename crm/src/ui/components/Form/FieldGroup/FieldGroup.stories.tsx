import type { Meta, StoryObj } from "@storybook/react-vite";
import FieldGroup from "./FieldGroup";
import Input from "../Input/Input";
import Select from "../Select/Select";

const meta = {
  title: "UI/FieldGroup",
  component: FieldGroup,
  tags: ["autodocs"],
  decorators: [
    (Story) => (
      <div className="max-w-xl">
        <Story />
      </div>
    ),
  ],
} satisfies Meta<typeof FieldGroup>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Column: Story = {
  args: {
    direction: "column",
    children: (
      <>
        <Input label="Name" />
        <Select label="Category">
          <option value="">Choose a category</option>
          <option value="cheese">Cheese</option>
        </Select>
      </>
    ),
  },
};

// Resize the viewport: below the sm breakpoint the row stacks into a column.
export const Row: Story = {
  args: {
    direction: "row",
    children: (
      <>
        <Select label="Category">
          <option value="">Choose a category</option>
          <option value="cheese">Cheese</option>
        </Select>
        <Input label="Available from" type="datetime-local" />
      </>
    ),
  },
};
