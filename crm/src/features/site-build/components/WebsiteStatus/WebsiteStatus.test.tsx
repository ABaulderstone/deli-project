import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { formatTime } from "../../../../lib/format-date";
import type { SiteBuildResponse } from "../../types";
import WebsiteStatus from "./WebsiteStatus";

const idle: SiteBuildResponse = {
  enabled: true,
  state: "IDLE",
  lastPublishedAt: "2026-12-15T05:20:00Z",
  lastRequestedAt: "2026-12-15T05:18:00Z",
  publishesAt: null,
};

const renderStatus = (
  status: SiteBuildResponse,
  props: Partial<Parameters<typeof WebsiteStatus>[0]> = {},
) => {
  const onPublish = vi.fn();
  render(
    <WebsiteStatus
      status={status}
      publishing={false}
      published={false}
      onPublish={onPublish}
      {...props}
    />,
  );
  return { onPublish };
};

/** The status line (the first status region; the second is the publish message). */
const statusLine = () => screen.getAllByRole("status")[0];

describe("WebsiteStatus", () => {
  it("shows when it was last published and last requested", () => {
    renderStatus(idle);

    expect(
      document.querySelector(`time[datetime="${idle.lastPublishedAt}"]`),
    ).not.toBeNull();
    expect(
      document.querySelector(`time[datetime="${idle.lastRequestedAt}"]`),
    ).not.toBeNull();
    expect(within(statusLine()).getByText("Up to date")).toBeInTheDocument();
  });

  it("says when nothing has been published yet", () => {
    renderStatus({ ...idle, lastPublishedAt: null, lastRequestedAt: null });

    expect(screen.getByText("Not published yet")).toBeInTheDocument();
    expect(screen.getByText("None yet")).toBeInTheDocument();
  });

  it("while changes wait, says about when they publish", () => {
    const publishesAt = "2026-12-15T05:25:00Z";
    renderStatus({ ...idle, state: "WAITING", publishesAt });

    expect(statusLine()).toHaveTextContent("Changes waiting");
    expect(statusLine()).toHaveTextContent(
      `Publishing at about ${formatTime(publishesAt)}.`,
    );
  });

  it("while building, says it's publishing now", () => {
    renderStatus({ ...idle, state: "BUILDING" });

    expect(statusLine()).toHaveTextContent(
      "Publishing now. This takes a few minutes.",
    );
  });

  it("when the status is unknown, says changes still go live", () => {
    renderStatus({ ...idle, state: "UNKNOWN" });

    expect(statusLine()).toHaveTextContent("Couldn't check the website");
    expect(statusLine()).toHaveTextContent(
      "Changes still go live on their own",
    );
  });

  it("publishes when the button is pressed", async () => {
    const user = userEvent.setup();
    const { onPublish } = renderStatus(idle);

    await user.click(
      screen.getByRole("button", { name: "Publish changes now" }),
    );

    expect(onPublish).toHaveBeenCalledOnce();
  });

  it("disables the button while publishing, then says it started", () => {
    const { rerender } = render(
      <WebsiteStatus
        status={idle}
        publishing
        published={false}
        onPublish={() => {}}
      />,
    );
    expect(screen.getByRole("button", { name: "Publishing…" })).toBeDisabled();

    rerender(
      <WebsiteStatus
        status={idle}
        publishing={false}
        published
        onPublish={() => {}}
      />,
    );
    expect(
      screen.getByText(
        "Publishing started. The website updates in a few minutes.",
      ),
    ).toBeInTheDocument();
  });

  it("shows why publishing failed", () => {
    renderStatus(idle, { publishError: "GitHub didn't accept the request." });

    const alert = screen.getByRole("alert");
    expect(alert).toHaveTextContent("Couldn't publish");
    expect(alert).toHaveTextContent("GitHub didn't accept the request.");
  });

  it("without publishing set up, explains and offers no button", () => {
    renderStatus({ ...idle, enabled: false });

    expect(
      screen.getByText(/Publishing isn't set up in this environment/),
    ).toBeInTheDocument();
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });
});
