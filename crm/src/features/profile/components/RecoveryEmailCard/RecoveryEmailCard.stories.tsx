import type { Meta, StoryObj } from "@storybook/react-vite";
import { editor } from "../../../../test/mock-fetch";
import RecoveryEmailCard from "./RecoveryEmailCard";

const meta = {
  title: "Profile/RecoveryEmailCard",
  component: RecoveryEmailCard,
  decorators: [
    (Story) => (
      <div className="max-w-2xl">
        <Story />
      </div>
    ),
  ],
  args: {
    user: { ...editor, recoveryEmail: null },
    onSet: () => {},
    onRemove: () => {},
    onResend: () => {},
  },
} satisfies Meta<typeof RecoveryEmailCard>;

export default meta;
type Story = StoryObj<typeof meta>;

export const NoneSet: Story = {};
export const NotConfirmed: Story = {
  args: {
    user: { ...editor, recoveryEmail: "me@home.test" },
    status: "We've sent a confirmation link to me@home.test.",
  },
};
export const Confirmed: Story = {
  args: {
    user: {
      ...editor,
      recoveryEmail: "me@home.test",
      recoveryEmailVerified: true,
    },
  },
};
