import { QueryClientProvider } from "@tanstack/react-query";
import { render } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import {
  createMemoryRouter,
  RouterProvider,
  type InitialEntry,
} from "react-router";
import { createQueryClient } from "../lib/query-client";
import { routes } from "../app/routes";

/**
 * Renders the real route tree at `path`, with a fresh QueryClient per test so cached data never
 * leaks between tests (retries happen immediately). Mock the API first with `mockFetch(...)`.
 * Pages behind the auth guard need a signed-in user, e.g. `mockFetch({ ...signedIn() })`.
 * Pass `{ pathname, state }` instead of a path to arrive with location state.
 */
export function renderRoute(path: InitialEntry) {
  const router = createMemoryRouter(routes, { initialEntries: [path] });
  const queryClient = createQueryClient({ retryDelay: 0 });
  const user = userEvent.setup();

  render(
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  );

  return { router, queryClient, user };
}
