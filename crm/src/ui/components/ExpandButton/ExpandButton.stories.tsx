import type { Meta, StoryObj } from "@storybook/react-vite";
import { fn } from "storybook/test";
import ExpandButton from "./ExpandButton";
import { useState } from "react";

const meta = {
  title: "UI/ExpandButton",
  component: ExpandButton,
  tags: ["autodocs"],
  args: {
    label: "Description",
    expanded: false,
    onClick: fn(),
  },
} satisfies Meta<typeof ExpandButton>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Collapsed: Story = {};
export const Expanded: Story = {
  args: { expanded: true },
};

export const Interactive: Story = {
  args: { controls: "interactive-panel" },
  render: function Render(args) {
    const [expanded, setExpanded] = useState(false);
    return (
      <div>
        <ExpandButton
          {...args}
          expanded={expanded}
          onClick={() => setExpanded((current) => !current)}
        />
        <div id="interactive-panel" hidden={!expanded} className="mt-2 text-sm">
          More details here
        </div>
      </div>
    );
  },
};
