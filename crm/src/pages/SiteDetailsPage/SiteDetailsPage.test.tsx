import { screen, waitFor, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { SAVED_MESSAGE } from "../../features/shop/components/EditOpeningHours/EditOpeningHours";
import type {
  BannerResponse,
  OpeningHoursResponse,
} from "../../features/shop/types";
import type { SiteBuildResponse } from "../../features/site-build/types";
import { mockFetch, respond, signedIn } from "../../test/mock-fetch";
import { renderRoute } from "../../test/test-utils";

const savedWeek: OpeningHoursResponse = {
  days: [
    { day: "MONDAY", opens: "08:00", closes: "18:00" },
    { day: "TUESDAY", opens: "08:00", closes: "18:00" },
    { day: "WEDNESDAY", opens: "08:00", closes: "18:00" },
    { day: "THURSDAY", opens: "08:00", closes: "18:00" },
    { day: "FRIDAY", opens: "08:00", closes: "18:00" },
    { day: "SATURDAY", opens: "08:00", closes: "17:00" },
    { day: "SUNDAY", opens: null, closes: null },
  ],
};

const day = async (name: string) => screen.findByRole("group", { name });

const hoursSection = () =>
  within(screen.getByRole("region", { name: "Opening hours" }));
const bannerSection = () =>
  within(screen.getByRole("region", { name: "Website banner" }));

const offBanner: BannerResponse = {
  enabled: false,
  text: null,
  link: null,
  startsAt: null,
  endsAt: null,
};

const notSetUp: SiteBuildResponse = {
  enabled: false,
  state: "IDLE",
  lastPublishedAt: null,
  lastRequestedAt: null,
  publishesAt: null,
};

/** The banner and website sections' requests, so hours tests don't trip over them. */
const bannerRoutes = (banner: BannerResponse = offBanner) => ({
  "GET /site/build": respond.json(200, notSetUp),
  "GET /shop/banner": respond.json(200, banner),
  "GET /categories": respond.json(200, [
    {
      id: "c-cheese",
      name: "Cheese",
      slug: "cheese",
      sortOrder: 0,
      active: true,
    },
  ]),
});

describe("SiteDetailsPage", () => {
  it("is reached from the navigation", async () => {
    mockFetch({
      ...signedIn(),
      "GET /dashboard/summary": respond.empty(503),
      "GET /shop/hours": respond.json(200, savedWeek),
    });
    const { user, router } = renderRoute("/");

    await user.click(
      (await screen.findAllByRole("link", { name: "Site details" }))[0],
    );

    expect(router.state.location.pathname).toBe("/site");
    expect(
      await screen.findByRole("heading", { level: 1, name: "Site details" }),
    ).toBeInTheDocument();
  });

  it("saves the whole week, sending closed days without times", async () => {
    const api = mockFetch({
      ...signedIn(),
      ...bannerRoutes(),
      "GET /shop/hours": respond.json(200, savedWeek),
      "PUT /shop/hours": respond.json(200, {
        days: savedWeek.days.map((d) =>
          d.day === "SUNDAY" ? { ...d, opens: "10:00", closes: "14:00" } : d,
        ),
      }),
    });
    const { user } = renderRoute("/site");

    const sunday = await day("Sunday");
    await user.click(within(sunday).getByRole("switch"));
    const opens = within(sunday).getByLabelText("Opens");
    await user.clear(opens);
    await user.type(opens, "10:00");
    const closes = within(sunday).getByLabelText("Closes");
    await user.clear(closes);
    await user.type(closes, "14:00");
    await user.click(hoursSection().getByRole("button", { name: "Save" }));

    expect(hoursSection().getByRole("status")).toHaveTextContent(SAVED_MESSAGE);
    const [put] = api.to("PUT /shop/hours");
    expect(put.body).toEqual({
      days: savedWeek.days.map((d) =>
        d.day === "SUNDAY" ? { ...d, opens: "10:00", closes: "14:00" } : d,
      ),
    });
    expect(hoursSection().getByRole("button", { name: "Save" })).toBeDisabled();
  });

  it("shows the API's field errors on the day they belong to", async () => {
    mockFetch({
      ...signedIn(),
      ...bannerRoutes(),
      "GET /shop/hours": respond.json(200, savedWeek),
      "PUT /shop/hours": respond.problem(400, "validation-error", {
        errors: { "days[0].closes": ["must be after the opening time"] },
      }),
    });
    const { user } = renderRoute("/site");

    await user.click(within(await day("Sunday")).getByRole("switch"));
    await user.click(hoursSection().getByRole("button", { name: "Save" }));

    const closes = within(await day("Monday")).getByLabelText("Closes");
    await waitFor(() =>
      expect(closes).toHaveAccessibleDescription(
        "must be after the opening time",
      ),
    );
  });

  it("offers Try again when the hours can't be loaded", async () => {
    mockFetch({
      ...signedIn(),
      ...bannerRoutes(),
      "GET /shop/hours": [
        respond.empty(503),
        respond.empty(503),
        respond.json(200, savedWeek),
      ],
    });
    const { user } = renderRoute("/site");

    await user.click(
      await screen.findByRole(
        "button",
        { name: "Try again" },
        { timeout: 3000 },
      ),
    );

    expect(await day("Monday")).toBeInTheDocument();
  });

  describe("banner", () => {
    it("says it's off, then saves it on with a product link", async () => {
      const api = mockFetch({
        ...signedIn(),
        ...bannerRoutes(),
        "GET /shop/hours": respond.json(200, savedWeek),
        "GET /products": respond.json(200, {
          content: [{ id: "p-brie", name: "Brie" }],
          page: 1,
          size: 100,
          totalElements: 1,
          totalPages: 1,
          previousPage: null,
          nextPage: null,
        }),
        "PUT /shop/banner": respond.json(200, {
          enabled: true,
          text: "Brie of the week",
          link: { type: "PRODUCT", id: "p-brie", name: "Brie" },
          startsAt: null,
          endsAt: null,
        }),
      });
      const { user } = renderRoute("/site");

      await screen.findByLabelText("Text");
      expect(bannerSection().getByText("Off")).toBeInTheDocument();
      await user.click(bannerSection().getByRole("switch"));
      await user.type(
        bannerSection().getByLabelText("Text"),
        "Brie of the week",
      );
      await user.selectOptions(
        bannerSection().getByLabelText("Links to"),
        "A product",
      );
      await user.selectOptions(
        await bannerSection().findByRole("combobox", { name: "Product" }),
        "Brie",
      );
      await user.click(bannerSection().getByRole("button", { name: "Save" }));

      await waitFor(() =>
        expect(bannerSection().getByText("Showing")).toBeInTheDocument(),
      );
      const productsQuery = api.to("GET /products")[0].query;
      expect(productsQuery.get("active")).toBe("true");
      expect(productsQuery.get("size")).toBe("100");
      expect(api.to("PUT /shop/banner")[0].body).toEqual({
        enabled: true,
        text: "Brie of the week",
        link: { type: "PRODUCT", id: "p-brie" },
        startsAt: null,
        endsAt: null,
      });
    });

    it("puts an unknown link target's error on the picker", async () => {
      mockFetch({
        ...signedIn(),
        ...bannerRoutes({
          enabled: true,
          text: "Cheese week",
          link: { type: "CATEGORY", id: "c-cheese", name: "Cheese" },
          startsAt: null,
          endsAt: null,
        }),
        "GET /shop/hours": respond.json(200, savedWeek),
        "PUT /shop/banner": respond.problem(400, "validation-error", {
          errors: { "link.id": ["doesn't match a category"] },
        }),
      });
      const { user } = renderRoute("/site");

      const text = await screen.findByLabelText("Text");
      await user.type(text, "!");
      await user.click(bannerSection().getByRole("button", { name: "Save" }));

      await waitFor(() =>
        expect(
          bannerSection().getByLabelText("Category"),
        ).toHaveAccessibleDescription("doesn't match a category"),
      );
    });
  });
  describe("website", () => {
    const websiteSection = () =>
      within(screen.getByRole("region", { name: "Website" }));
    const published: SiteBuildResponse = {
      enabled: true,
      state: "IDLE",
      lastPublishedAt: "2026-12-15T05:20:00Z",
      lastRequestedAt: "2026-12-15T05:18:00Z",
      publishesAt: null,
    };

    it("old /shop links open Site details", async () => {
      mockFetch({
        ...signedIn(),
        ...bannerRoutes(),
        "GET /shop/hours": respond.json(200, savedWeek),
      });
      const { router } = renderRoute("/shop");

      expect(
        await screen.findByRole("heading", { level: 1, name: "Site details" }),
      ).toBeInTheDocument();
      expect(router.state.location.pathname).toBe("/site");
    });

    it("comes first and says when the website was last published", async () => {
      mockFetch({
        ...signedIn(),
        ...bannerRoutes(),
        "GET /site/build": respond.json(200, published),
        "GET /shop/hours": respond.json(200, savedWeek),
      });
      renderRoute("/site");

      const website = await screen.findByRole("region", { name: "Website" });
      expect(screen.getAllByRole("region")[0]).toBe(website);
      const lastPublished = await within(website).findByText(
        (_, element) =>
          element?.tagName === "TIME" &&
          element.getAttribute("datetime") === published.lastPublishedAt,
      );
      expect(lastPublished).toBeInTheDocument();
      expect(within(website).getByText("Up to date")).toBeInTheDocument();
    });

    it("publishes now and says it started", async () => {
      const api = mockFetch({
        ...signedIn(),
        ...bannerRoutes(),
        "GET /site/build": respond.json(200, published),
        "POST /site/build": respond.json(202, {
          requestedAt: "2026-12-15T05:30:00Z",
        }),
        "GET /shop/hours": respond.json(200, savedWeek),
      });
      const { user } = renderRoute("/site");

      await user.click(
        await screen.findByRole("button", { name: "Publish changes now" }),
      );

      expect(
        await websiteSection().findByText(
          "Publishing started. The website updates in a few minutes.",
        ),
      ).toBeInTheDocument();
      expect(api.to("POST /site/build")).toHaveLength(1);
    });

    it("shows why publishing failed", async () => {
      mockFetch({
        ...signedIn(),
        ...bannerRoutes(),
        "GET /site/build": respond.json(200, published),
        "POST /site/build": respond.problem(503, "service-unavailable", {
          detail: "GitHub didn't accept the request, so nothing was published.",
        }),
        "GET /shop/hours": respond.json(200, savedWeek),
      });
      const { user } = renderRoute("/site");

      await user.click(
        await screen.findByRole("button", { name: "Publish changes now" }),
      );

      expect(
        await websiteSection().findByText(
          "GitHub didn't accept the request, so nothing was published.",
        ),
      ).toBeInTheDocument();
    });

    it("says when publishing isn't set up, with no button", async () => {
      mockFetch({
        ...signedIn(),
        ...bannerRoutes(),
        "GET /shop/hours": respond.json(200, savedWeek),
      });
      renderRoute("/site");

      expect(
        await screen.findByText(/Publishing isn't set up in this environment/),
      ).toBeInTheDocument();
      expect(
        screen.queryByRole("button", { name: "Publish changes now" }),
      ).not.toBeInTheDocument();
    });
  });
});
