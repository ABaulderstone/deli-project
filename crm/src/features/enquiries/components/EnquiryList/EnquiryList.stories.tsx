import type { Meta, StoryObj } from "@storybook/react-vite";
import { MemoryRouter } from "react-router";
import { enquiryResponse } from "../../../../test/enquiry-fixtures";
import EnquiryList from "./EnquiryList";

const meta = {
  title: "Enquiries/EnquiryList",
  component: EnquiryList,
  decorators: [
    (Story) => (
      <MemoryRouter>
        <Story />
      </MemoryRouter>
    ),
  ],
  args: {
    enquiries: [
      enquiryResponse(),
      enquiryResponse({
        id: "e-jo",
        name: "Jo Nguyen",
        type: "Wholesale",
        message:
          "We run a small café and would like to stock your sourdough and a few cheeses each week. Could we talk about wholesale prices and delivery days?",
        status: "REPLIED",
      }),
      enquiryResponse({
        id: "e-alex",
        name: "Alex",
        type: "General question",
        message: "Are you open on Boxing Day?",
        status: "CLOSED",
      }),
    ],
  },
} satisfies Meta<typeof EnquiryList>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Default: Story = {};
