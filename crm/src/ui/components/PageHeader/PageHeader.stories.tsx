import type { Meta, StoryObj } from "@storybook/react-vite";
import PageHeader from "./PageHeader";
import Button from "../Button/Button";

const meta = {
  title: "UI/PageHeader",
  component: PageHeader,
  tags: ["autodocs"],
  args: {
    title: "Categories",
  },
} satisfies Meta<typeof PageHeader>;

export default meta;
type Story = StoryObj<typeof meta>;

export const TitleOnly: Story = {};

export const WithDescription: Story = {
  args: { description: "Group products for the storefront menu." },
};

export const WithActions: Story = {
  args: {
    description: "Group products for the storefront menu.",
    actions: <Button>Add category</Button>,
  },
};
