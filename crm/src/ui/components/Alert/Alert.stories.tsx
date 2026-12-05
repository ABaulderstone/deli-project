import type { Meta, StoryObj } from "@storybook/react-vite";
import Alert from "./Alert";

const meta = {
  title: "UI/Alert",
  component: Alert,
  tags: ["autodocs"],
  decorators: [
    (Story) => (
      <div className="max-w-xl">
        <Story />
      </div>
    ),
  ],
} satisfies Meta<typeof Alert>;

export default meta;
type Story = StoryObj<typeof Alert>;

export const ErrorState: Story = {
  args: {
    variant: "error",
    children: "Failed to load categories",
  },
};

export const WarningState: Story = {
  args: {
    variant: "warning",
    children: "Failed to refresh categories",
  },
};

export const InfoState: Story = {
  args: {
    variant: "info",
    children: "No categories yet",
  },
};

export const WithTitle: Story = {
  args: {
    variant: "error",
    title: "Failed to load categories",
    children: "Check your network connection",
  },
};
