import type { Meta, StoryObj } from "@storybook/react-vite";
import { fn } from "storybook/test";
import {
  enquiryDetailResponse,
  enquiryReply,
} from "../../../../test/enquiry-fixtures";
import EnquiryDetails from "./EnquiryDetails";

const meta = {
  title: "Enquiries/EnquiryDetails",
  component: EnquiryDetails,
  args: {
    enquiry: enquiryDetailResponse(),
    replyForm: (
      <p className="text-sm">(The reply form: see EnquiryReplyForm.)</p>
    ),
    onChangeStatus: fn(),
    saving: false,
  },
} satisfies Meta<typeof EnquiryDetails>;

export default meta;
type Story = StoryObj<typeof meta>;

export const New: Story = {};
export const Replied: Story = {
  args: {
    enquiry: enquiryDetailResponse({
      status: "REPLIED",
      statusChangedAt: "2026-12-26T04:30:00Z",
      replies: [enquiryReply({ sentAt: "2026-12-26T04:30:00Z" })],
    }),
  },
};
export const NoPhone: Story = {
  args: { enquiry: enquiryDetailResponse({ phone: null }) },
};
export const ReplyingNotSetUp: Story = {
  args: { enquiry: enquiryDetailResponse({ canReply: false }) },
};
export const Saving: Story = { args: { saving: true } };
export const Failed: Story = {
  args: { error: "Couldn't reach the server. Check your connection." },
};
