import type { Meta, StoryObj } from "@storybook/react-vite";
import Switch from "./Switch";
import { useState, type ComponentProps } from "react";
import { fn } from "storybook/test";

const meta = {
  title: "UI/Switch",
  component: Switch,
  tags: ["autodocs"],
  args: {
    label: "Change Option",
    checked: false,
    disabled: false,
    variant: "inline",
    onChange: fn(),
  },
} satisfies Meta<typeof Switch>;

export default meta;
type Story = StoryObj<typeof meta>;

function InteractiveSwitch(args: ComponentProps<typeof Switch>) {
  const [checked, setChecked] = useState(args.checked);

  return (
    <Switch
      {...args}
      checked={checked}
      onChange={(nextChecked) => {
        setChecked(nextChecked);
        args.onChange(nextChecked);
      }}
    />
  );
}

export const Default: Story = {
  render: (args) => <InteractiveSwitch {...args} />,
};

export const On: Story = {
  args: { checked: true },
  render: (args) => <InteractiveSwitch {...args} />,
};

export const Stacked: Story = {
  args: { variant: "stacked" },
  render: (args) => <InteractiveSwitch {...args} />,
};

export const Disabled: Story = {
  args: { disabled: true },
  render: (args) => <InteractiveSwitch {...args} />,
};

export const DisabledOn: Story = {
  args: { disabled: true, checked: true },
  render: (args) => <InteractiveSwitch {...args} />,
};
