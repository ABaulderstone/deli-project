import type { Meta, StoryObj } from "@storybook/react-vite";
import { MemoryRouter } from "react-router";
import Pagination from "./Pagination";

const meta = {
  title: "UI/Pagination",
  component: Pagination,
  decorators: [
    (Story) => (
      <MemoryRouter>
        <div className="max-w-2xl">
          <Story />
        </div>
      </MemoryRouter>
    ),
  ],
  args: {
    page: 2,
    totalPages: 5,
    previousPage: 1,
    nextPage: 3,
    hrefFor: (page: number) => `?page=${page}`,
  },
} satisfies Meta<typeof Pagination>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Middle: Story = {};
export const FirstPage: Story = {
  args: { page: 1, previousPage: null, nextPage: 2 },
};
export const LastPage: Story = {
  args: { page: 5, previousPage: 4, nextPage: null },
};
