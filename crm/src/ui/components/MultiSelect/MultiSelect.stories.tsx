import type { Meta, StoryObj } from "@storybook/react-vite";
import { useState } from "react";
import MultiSelect from "./MultiSelect";

const options = [
  { value: "c1", label: "Cheese" },
  { value: "c2", label: "Olives & Antipasti" },
  { value: "c3", label: "Charcuterie" },
  { value: "c4", label: "Seasonal", hint: "inactive" },
];

function Wrapper({ initial = [] }: { initial?: string[] }) {
  const [selected, setSelected] = useState(initial);
  return (
    <div className="max-w-xs pb-72">
      <MultiSelect
        label="Categories"
        options={options}
        selected={selected}
        onChange={setSelected}
        placeholder="All categories"
        summary={(n) => `${n} categories`}
      />
    </div>
  );
}

const meta = {
  title: "UI/MultiSelect",
  component: Wrapper,
} satisfies Meta<typeof Wrapper>;

export default meta;
type Story = StoryObj<typeof meta>;

export const NothingPicked: Story = {};
export const OnePicked: Story = { args: { initial: ["c1"] } };
export const SeveralPicked: Story = { args: { initial: ["c1", "c3"] } };
