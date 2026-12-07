import type { Meta, StoryObj } from "@storybook/react-vite";
import { MemoryRouter } from "react-router";
import { attention } from "../../../../test/dashboard-fixtures";
import AttentionCard from "./AttentionCard";

const meta = {
  title: "Dashboard/AttentionCard",
  component: AttentionCard,
  decorators: [
    (Story) => (
      <MemoryRouter>
        <div className="max-w-sm">
          <Story />
        </div>
      </MemoryRouter>
    ),
  ],
  args: {
    title: "No image",
    allClearText: "Every active product has an image.",
    attention: attention(3),
  },
} satisfies Meta<typeof AttentionCard>;

export default meta;
type Story = StoryObj<typeof meta>;

export const SomeToCheck: Story = {};
export const AllSet: Story = { args: { attention: attention(0) } };
export const MoreThanListed: Story = { args: { attention: attention(14) } };
export const WithHint: Story = {
  args: {
    title: "Missing prices",
    hint: "A size without a retail price. Prices aren't on the website, so this is for staff.",
    allClearText: "Every active size has a retail price.",
  },
};
