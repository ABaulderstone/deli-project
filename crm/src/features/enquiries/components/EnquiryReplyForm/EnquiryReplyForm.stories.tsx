import { zodResolver } from "@hookform/resolvers/zod";
import type { Meta, StoryObj } from "@storybook/react-vite";
import { useForm } from "react-hook-form";
import EnquiryReplyForm from "./EnquiryReplyForm";
import { enquiryReplySchema, type EnquiryReplyValues } from "./schema";

/** Owns useForm, as SendEnquiryReply does. */
function Wrapper({
  status,
  submitting,
}: {
  status?: string;
  submitting?: boolean;
}) {
  const methods = useForm<EnquiryReplyValues>({
    resolver: zodResolver(enquiryReplySchema),
    defaultValues: { body: "" },
  });
  return (
    <div className="max-w-xl">
      <EnquiryReplyForm
        methods={methods}
        onSubmit={() => {}}
        customerName="Sam Taylor"
        status={status}
        submitting={submitting}
      />
    </div>
  );
}

const meta = {
  title: "Enquiries/EnquiryReplyForm",
  component: Wrapper,
} satisfies Meta<typeof Wrapper>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};
export const Sending: Story = { args: { submitting: true } };
export const JustSent: Story = {
  args: { status: "Reply sent to sam@example.com." },
};
