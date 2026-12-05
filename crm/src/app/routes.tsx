import type { RouteObject } from "react-router";
import AppShell from "./AppShell/AppShell";
import CategoriesPage from "../pages/CategoriesPage/CategoriesPage";
import DashboardPage from "../pages/DashboardPage/DashboardPage";
import ErrorPage from "../pages/ErrorPage/ErrorPage";
import LoginPage from "../pages/LoginPage/LoginPage";
import NotFoundPage from "../pages/NotFoundPage/NotFoundPage";
import ProductsPage from "../pages/ProductsPage/ProductsPage";

/**
 * The route tree, shared by the browser router (router.ts) and tests (createMemoryRouter).
 *
 * - Public pages (login, and later forgot/reset password) sit outside the AppShell.
 * - Everything inside AppShell will be wrapped in a RequireAuth guard in Phase 2.
 * - The catch-all lives inside the shell, so a mistyped URL keeps the navigation visible.
 */
export const routes: RouteObject[] = [
  { path: "/login", element: <LoginPage />, errorElement: <ErrorPage /> },
  {
    path: "/",
    element: <AppShell />,
    errorElement: <ErrorPage />,
    children: [
      { index: true, element: <DashboardPage /> },
      { path: "categories", element: <CategoriesPage /> },
      { path: "products", element: <ProductsPage /> },
      { path: "*", element: <NotFoundPage /> },
    ],
  },
];
