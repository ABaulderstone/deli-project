import type { Meta, StoryObj } from "@storybook/react-vite";
import { fn } from "storybook/test";
import IconButton from "./IconButton";
import { faPen, faTrash } from "@fortawesome/free-solid-svg-icons";

const meta = {
  title: "UI/IconButton",
  component: IconButton,
  tags: ["autodocs"],
  args: {
    icon: faPen,
    label: "Edit",
    onClick: fn(),
  },
} satisfies Meta<typeof IconButton>;
export default meta;
type Story = StoryObj<typeof meta>;

export const Neutral: Story = {};
export const Danger: Story = {
  args: { icon: faTrash, label: "Delete", variant: "danger" },
};
export const Disabled: Story = {
  args: { disabled: true },
};

export const Variants: Story = {
  render: () => (
    <div className="flex items-center gap-2">
      <IconButton icon={faPen} label="Edit" />
      <IconButton icon={faTrash} label="Delete" variant="danger" />
      <IconButton icon={faPen} label="Edit (disabled)" disabled />
    </div>
  ),
};
