import type { Meta, StoryObj } from "@storybook/react-vite";
import { useState } from "react";
import { fn } from "storybook/test";

import Modal from "./Modal";
import Button from "../Button/Button";

// No "autodocs" tag on purpose: an open modal would take over the docs page.
const meta = {
  title: "UI/Modal",
  component: Modal,
  args: {
    open: false,
    onClose: fn(),
    title: "Add a category",
    children: null,
  },
} satisfies Meta<typeof Modal>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {
  render: function Render() {
    const [open, setOpen] = useState(false);

    return (
      <>
        <Button onClick={() => setOpen(true)}>Open modal</Button>
        <Modal
          open={open}
          onClose={() => setOpen(false)}
          title="Add a category"
        >
          <p className="text-sm">
            Press Escape, click the backdrop, or use the button to close.
          </p>
          <div className="mt-4 flex justify-end">
            <Button variant="secondary" onClick={() => setOpen(false)}>
              Close
            </Button>
          </div>
        </Modal>
      </>
    );
  },
};
