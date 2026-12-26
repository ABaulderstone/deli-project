import { expect, test } from "@playwright/test";
import type {
  EnquiryDetailResponse,
  EnquiryResponse,
} from "../src/features/enquiries/types";
import { E2E_CSRF_TOKEN, json, mockApi, pageOf } from "./mock-api";

const sam: EnquiryResponse = {
  id: "e-sam",
  receivedAt: "2026-12-26T01:02:03Z",
  name: "Sam Taylor",
  email: "sam@example.com",
  phone: null,
  type: "Hampers and gifts",
  message: "Could you make up a hamper for Friday?\nAround $80, mostly cheese.",
  page: "/contact",
  status: "NEW",
  statusChangedAt: null,
};
const samDetail: EnquiryDetailResponse = {
  ...sam,
  replies: [],
  canReply: true,
};

test.describe("enquiries", () => {
  test("opens a new enquiry from the list and marks it as replied", async ({
    page,
  }) => {
    const api = (await mockApi(page))
      .on("GET", "/enquiries", json(pageOf([sam])))
      .on("GET", "/enquiries/e-sam", json(samDetail))
      .on(
        "PATCH",
        "/enquiries/e-sam",
        json({
          ...samDetail,
          status: "REPLIED",
          statusChangedAt: "2026-12-26T03:00:00Z",
        }),
      );
    await page.goto("/");
    await page
      .getByRole("navigation", { name: "Primary" })
      .getByRole("link", { name: "Enquiries" })
      .click();

    await expect(
      page.getByRole("heading", { level: 1, name: "Enquiries" }),
    ).toBeVisible();
    await page
      .getByRole("list", { name: "Enquiries" })
      .getByRole("link", { name: "Sam Taylor" })
      .click();

    await expect(page).toHaveURL(/\/enquiries\/e-sam$/);
    await expect(page.getByRole("region", { name: "Message" })).toContainText(
      "mostly cheese",
    );
    await expect(
      page.getByRole("link", { name: "Reply by email" }),
    ).toHaveAttribute("href", /^mailto:sam@example\.com\?subject=/);

    await page.getByRole("button", { name: "Mark as replied" }).click();

    const status = page.getByRole("region", { name: "Status" });
    await expect(status.getByRole("status")).toContainText("Replied");
    await expect(status.getByRole("button", { name: "Close" })).toBeVisible();
    const [patch] = api.to("PATCH", "/enquiries/e-sam");
    expect(patch.body).toEqual({ status: "REPLIED" });
    expect(patch.headers["x-xsrf-token"]).toBe(E2E_CSRF_TOKEN);
  });

  test("replies from the CRM and shows the reply", async ({ page }) => {
    const api = (await mockApi(page))
      .on("GET", "/enquiries/e-sam", json(samDetail))
      .on(
        "POST",
        "/enquiries/e-sam/replies",
        json(
          {
            ...samDetail,
            status: "REPLIED",
            statusChangedAt: "2026-12-26T03:00:00Z",
            replies: [
              {
                id: "r-1",
                body: "Hi Sam,\nYes, Friday works.",
                sentBy: { id: "u-1", name: "Dev Editor" },
                sentAt: "2026-12-26T03:00:00Z",
              },
            ],
          },
          201,
        ),
      );
    await page.goto("/enquiries/e-sam");

    await page
      .getByLabel("Reply to Sam Taylor")
      .fill("Hi Sam,\nYes, Friday works.");
    await page.getByRole("button", { name: "Send reply" }).click();

    await expect(
      page.getByRole("region", { name: "Reply" }).getByRole("status"),
    ).toHaveText("Reply sent to sam@example.com.");
    await expect(
      page.getByRole("region", { name: "Status" }).getByRole("status"),
    ).toContainText("Replied");
    await expect(
      page.getByRole("list", { name: "Replies" }).getByRole("listitem"),
    ).toContainText("Yes, Friday works.");
    await expect(page.getByLabel("Reply to Sam Taylor")).toHaveValue("");
    const [post] = api.to("POST", "/enquiries/e-sam/replies");
    expect(post.body).toEqual({
      body: "Hi Sam,\nYes, Friday works.",
      requestId: expect.stringMatching(/^[0-9a-f-]{36}$/),
    });
    expect(post.headers["x-xsrf-token"]).toBe(E2E_CSRF_TOKEN);
  });

  test("goes from the dashboard's new enquiries to the list", async ({
    page,
  }) => {
    (await mockApi(page))
      .on(
        "GET",
        "/dashboard/summary",
        json({
          products: { active: 1, inactive: 0 },
          categories: { active: 1, inactive: 0 },
          withoutImage: { count: 0, products: [] },
          withoutDescription: { count: 0, products: [] },
          withoutPrices: { count: 0, products: [] },
          recentlyChanged: [],
          newEnquiries: 1,
        }),
      )
      .on("GET", "/enquiries", json(pageOf([sam])));
    await page.goto("/");

    const tile = page.getByRole("region", { name: "New enquiries" });
    await expect(tile).toContainText("1");
    await tile.getByRole("link", { name: "View enquiries" }).click();

    await expect(page).toHaveURL(/\/enquiries$/);
    await expect(
      page.getByRole("list", { name: "Enquiries" }).getByRole("listitem"),
    ).toHaveCount(1);
  });
});
