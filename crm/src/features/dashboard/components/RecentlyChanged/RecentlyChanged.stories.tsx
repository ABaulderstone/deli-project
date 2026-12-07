import type { Meta, StoryObj } from "@storybook/react-vite";
import { MemoryRouter } from "react-router";
import RecentlyChanged from "./RecentlyChanged";

const meta = {
  title: "Dashboard/RecentlyChanged",
  component: RecentlyChanged,
  decorators: [
    (Story) => (
      <MemoryRouter>
        <h2 id="recent" className="mb-3 text-lg font-semibold">
          Recently changed
        </h2>
        <Story />
      </MemoryRouter>
    ),
  ],
  args: {
    labelledBy: "recent",
    products: [
      {
        id: "p1",
        name: "Brie de Meaux",
        active: true,
        updatedAt: "2026-12-07T10:15:00Z",
      },
      {
        id: "p2",
        name: "Truffle Salt",
        active: false,
        updatedAt: "2026-12-06T16:40:00Z",
      },
      {
        id: "p3",
        name: "Kalamata olives",
        active: true,
        updatedAt: "2026-12-05T08:05:00Z",
      },
    ],
  },
} satisfies Meta<typeof RecentlyChanged>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};
