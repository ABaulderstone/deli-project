import type { Meta, StoryObj } from "@storybook/react-vite";
import WebsiteStatus from "./WebsiteStatus";

const inMinutes = (minutes: number) =>
  new Date(Date.now() + minutes * 60_000).toISOString();

const meta = {
  component: WebsiteStatus,
  args: {
    status: {
      enabled: true,
      state: "IDLE",
      lastPublishedAt: inMinutes(-42),
      lastRequestedAt: inMinutes(-45),
      publishesAt: null,
    },
    publishing: false,
    published: false,
    onPublish: () => {},
  },
} satisfies Meta<typeof WebsiteStatus>;

export default meta;
type Story = StoryObj<typeof meta>;

export const UpToDate: Story = {};

export const ChangesWaiting: Story = {
  args: {
    status: {
      ...meta.args.status,
      state: "WAITING",
      lastRequestedAt: inMinutes(-1),
      publishesAt: inMinutes(4),
    },
  },
};

export const Publishing: Story = {
  args: { status: { ...meta.args.status, state: "BUILDING" } },
};

export const PublishingWithMoreWaiting: Story = {
  args: {
    status: {
      ...meta.args.status,
      state: "BUILDING",
      publishesAt: inMinutes(5),
    },
  },
};

export const Unknown: Story = {
  args: { status: { ...meta.args.status, state: "UNKNOWN" } },
};

export const NeverPublished: Story = {
  args: {
    status: {
      ...meta.args.status,
      lastPublishedAt: null,
      lastRequestedAt: null,
    },
  },
};

export const SendingPublish: Story = { args: { publishing: true } };

export const PublishStarted: Story = { args: { published: true } };

export const PublishFailed: Story = {
  args: {
    publishError:
      "GitHub didn't accept the request, so nothing was published. Try again in a minute: changes still go live on their own within about 10 minutes.",
  },
};

export const NotSetUp: Story = {
  args: { status: { ...meta.args.status, enabled: false } },
};
