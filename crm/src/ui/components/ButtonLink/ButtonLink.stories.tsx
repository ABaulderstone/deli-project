import type { Meta, StoryObj } from "@storybook/react-vite";
import { MemoryRouter } from "react-router";
import ButtonLink from "./ButtonLink";

const meta = {
  title: "UI/ButtonLink",
  component: ButtonLink,
  tags: ["autodocs"],
  args: { to: "/products/new", children: "Add product", variant: "primary" },
  decorators: [
    (Story) => (
      <MemoryRouter>
        <Story />
      </MemoryRouter>
    ),
  ],
} satisfies Meta<typeof ButtonLink>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Primary: Story = {};
export const Secondary: Story = {
  args: { children: "Back to products", variant: "secondary" },
};
