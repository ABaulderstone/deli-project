import { QueryClientProvider } from "@tanstack/react-query";
import { render } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { createMemoryRouter, RouterProvider } from "react-router";
import { createQueryClient } from "../lib/query-client";
import { routes } from "../app/routes";

/**
 * Renders the real route tree at `path`, with a fresh QueryClient per test so cached data
 * never leaks between tests. Use for page-level and navigation tests. Components are still
 * tested on their own with plain `render`.
 */
export function renderRoute(path: string) {
  const router = createMemoryRouter(routes, { initialEntries: [path] });
  const queryClient = createQueryClient();
  const user = userEvent.setup();

  render(
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  );

  return { router, queryClient, user };
}
