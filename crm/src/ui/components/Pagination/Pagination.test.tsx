import { render, screen, within } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import Pagination from "./Pagination";

const renderPagination = (page: number, totalPages: number) =>
  render(
    <MemoryRouter>
      <Pagination
        page={page}
        totalPages={totalPages}
        previousPage={page > 1 ? page - 1 : null}
        nextPage={page < totalPages ? page + 1 : null}
        hrefFor={(p) => `/things?page=${p}`}
        label="Things pages"
      />
    </MemoryRouter>,
  );

describe("Pagination", () => {
  it("links to the previous and next pages", () => {
    renderPagination(2, 3);

    const nav = screen.getByRole("navigation", { name: "Things pages" });
    expect(nav).toHaveTextContent("Page 2 of 3");
    expect(within(nav).getByRole("link", { name: "Previous" })).toHaveAttribute(
      "href",
      "/things?page=1",
    );
    expect(within(nav).getByRole("link", { name: "Next" })).toHaveAttribute(
      "href",
      "/things?page=3",
    );
  });

  it("disables Previous on the first page and Next on the last", () => {
    renderPagination(1, 2);
    expect(screen.queryByRole("link", { name: "Previous" })).toBeNull();
    expect(screen.getByText("Previous")).toHaveAttribute(
      "aria-disabled",
      "true",
    );
  });

  it("renders nothing for a single page", () => {
    renderPagination(1, 1);
    expect(screen.queryByRole("navigation")).toBeNull();
  });
});
