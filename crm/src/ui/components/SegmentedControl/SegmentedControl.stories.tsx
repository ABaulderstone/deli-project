import type { Meta, StoryObj } from "@storybook/react-vite";
import { useState } from "react";
import SegmentedControl from "./SegmentedControl";

const options = [
  { value: "all", label: "All" },
  { value: "active", label: "Active" },
  { value: "inactive", label: "Inactive" },
] as const;

function Wrapper() {
  const [value, setValue] = useState<(typeof options)[number]["value"]>("all");
  return (
    <SegmentedControl
      label="Status"
      options={options}
      value={value}
      onChange={setValue}
    />
  );
}

const meta = {
  title: "UI/SegmentedControl",
  component: Wrapper,
} satisfies Meta<typeof Wrapper>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};
