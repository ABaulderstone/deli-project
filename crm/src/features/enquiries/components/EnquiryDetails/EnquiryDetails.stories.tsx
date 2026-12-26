import type { Meta, StoryObj } from "@storybook/react-vite";
import { fn } from "storybook/test";
import { enquiryResponse } from "../../../../test/enquiry-fixtures";
import EnquiryDetails from "./EnquiryDetails";

const meta = {
  title: "Enquiries/EnquiryDetails",
  component: EnquiryDetails,
  args: {
    enquiry: enquiryResponse(),
    onChangeStatus: fn(),
    saving: false,
  },
} satisfies Meta<typeof EnquiryDetails>;

export default meta;
type Story = StoryObj<typeof meta>;

export const New: Story = {};
export const Replied: Story = {
  args: {
    enquiry: enquiryResponse({
      status: "REPLIED",
      statusChangedAt: "2026-12-26T04:30:00Z",
    }),
  },
};
export const NoPhone: Story = {
  args: { enquiry: enquiryResponse({ phone: null }) },
};
export const Saving: Story = { args: { saving: true } };
export const Failed: Story = {
  args: { error: "Couldn't reach the server. Check your connection." },
};
