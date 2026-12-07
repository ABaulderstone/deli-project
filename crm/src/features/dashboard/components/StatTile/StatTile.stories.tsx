import type { Meta, StoryObj } from "@storybook/react-vite";
import { MemoryRouter } from "react-router";
import StatTile from "./StatTile";

const meta = {
  title: "Dashboard/StatTile",
  component: StatTile,
  decorators: [
    (Story) => (
      <MemoryRouter>
        <div className="max-w-xs">
          <Story />
        </div>
      </MemoryRouter>
    ),
  ],
  args: {
    label: "Active products",
    value: 18,
    detail: "1 inactive",
    to: "/products",
    linkLabel: "View products",
  },
} satisfies Meta<typeof StatTile>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};
export const WithoutLink: Story = { args: { to: undefined } };
