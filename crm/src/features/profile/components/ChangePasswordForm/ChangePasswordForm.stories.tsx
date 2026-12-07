import { zodResolver } from "@hookform/resolvers/zod";
import type { Meta, StoryObj } from "@storybook/react-vite";
import { useForm } from "react-hook-form";
import ChangePasswordForm from "./ChangePasswordForm";
import {
  changePasswordDefaults,
  changePasswordSchema,
  type ChangePasswordValues,
} from "./schema";

/** Owns useForm, as ChangePassword does. Submit empty to see the messages. */
function Wrapper({ status }: { status?: string }) {
  const methods = useForm<ChangePasswordValues>({
    resolver: zodResolver(changePasswordSchema),
    defaultValues: changePasswordDefaults,
  });
  return (
    <div className="max-w-xl">
      <ChangePasswordForm
        methods={methods}
        onSubmit={() => {}}
        status={status}
      />
    </div>
  );
}

const meta = {
  title: "Profile/ChangePasswordForm",
  component: Wrapper,
} satisfies Meta<typeof Wrapper>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};
export const Changed: Story = {
  args: {
    status: "Password changed. You've been signed out on every other device.",
  },
};
