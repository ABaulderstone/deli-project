import { Navigate, type RouteObject } from "react-router";
import AppShell from "./AppShell/AppShell";
import AuthRoot from "./AuthRoot";
import RequireAuth from "../features/auth/components/RequireAuth/RequireAuth";
import CategoriesPage from "../pages/CategoriesPage/CategoriesPage";
import DashboardPage from "../pages/DashboardPage/DashboardPage";
import EnquiriesPage from "../pages/EnquiriesPage/EnquiriesPage";
import EnquiryPage from "../pages/EnquiryPage/EnquiryPage";
import ProfilePage from "../pages/ProfilePage/ProfilePage";
import ErrorPage from "../pages/ErrorPage/ErrorPage";
import ForgotPasswordPage from "../pages/ForgotPasswordPage/ForgotPasswordPage";
import LoginPage from "../pages/LoginPage/LoginPage";
import NewProductPage from "../pages/NewProductPage/NewProductPage";
import NotFoundPage from "../pages/NotFoundPage/NotFoundPage";
import ProductPage from "../pages/ProductPage/ProductPage";
import ProductsPage from "../pages/ProductsPage/ProductsPage";
import SiteDetailsPage from "../pages/SiteDetailsPage/SiteDetailsPage";
import ResetPasswordPage from "../pages/ResetPasswordPage/ResetPasswordPage";
import ConfirmRecoveryEmailPage from "../pages/ConfirmRecoveryEmailPage/ConfirmRecoveryEmailPage";
import TwoFactorPage from "../pages/TwoFactorPage/TwoFactorPage";
import TwoFactorSetupPage from "../pages/TwoFactorSetupPage/TwoFactorSetupPage";
import UsersPage from "../pages/UsersPage/UsersPage";

/**
 * The route tree, shared by the browser router (router.ts) and tests (createMemoryRouter).
 *
 * - AuthRoot (top) keeps every page in step with session events from any tab.
 * - Public pages (sign in and its two-factor steps, forgot and reset password) sit outside the
 *   guard and the shell.
 * - Everything else is behind RequireAuth, inside the AppShell.
 * - The catch-all lives inside the shell (and so behind the guard): a mistyped URL keeps the
 *   navigation visible, and signed-out visitors get the login page rather than a 404.
 */
export const routes: RouteObject[] = [
  {
    element: <AuthRoot />,
    errorElement: <ErrorPage />,
    children: [
      { path: "/login", element: <LoginPage /> },
      { path: "/login/two-factor", element: <TwoFactorPage /> },
      { path: "/login/two-factor/setup", element: <TwoFactorSetupPage /> },
      { path: "/forgot-password", element: <ForgotPasswordPage /> },
      { path: "/reset-password", element: <ResetPasswordPage /> },
      {
        path: "/confirm-recovery-email",
        element: <ConfirmRecoveryEmailPage />,
      },
      {
        element: <RequireAuth />,
        children: [
          {
            path: "/",
            element: <AppShell />,
            children: [
              { index: true, element: <DashboardPage /> },
              { path: "categories", element: <CategoriesPage /> },
              { path: "products", element: <ProductsPage /> },
              { path: "products/new", element: <NewProductPage /> },
              { path: "products/:id", element: <ProductPage /> },
              { path: "enquiries", element: <EnquiriesPage /> },
              { path: "enquiries/:id", element: <EnquiryPage /> },
              { path: "site", element: <SiteDetailsPage /> },
              // the page was "Shop details" at /shop until 2026-12-15: keep old bookmarks working
              { path: "shop", element: <Navigate to="/site" replace /> },
              { path: "users", element: <UsersPage /> },
              { path: "profile", element: <ProfilePage /> },
              { path: "*", element: <NotFoundPage /> },
            ],
          },
        ],
      },
    ],
  },
];
