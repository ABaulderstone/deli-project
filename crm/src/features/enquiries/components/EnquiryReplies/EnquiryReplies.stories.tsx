import type { Meta, StoryObj } from "@storybook/react-vite";
import { enquiryReply } from "../../../../test/enquiry-fixtures";
import EnquiryReplies from "./EnquiryReplies";

const meta = {
  title: "Enquiries/EnquiryReplies",
  component: EnquiryReplies,
  args: {
    replies: [
      enquiryReply(),
      enquiryReply({
        id: "r-2",
        body: "It's packed and waiting at the counter.",
        sentAt: "2026-12-27T23:15:00Z",
      }),
    ],
  },
} satisfies Meta<typeof EnquiryReplies>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};
