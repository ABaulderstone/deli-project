import { Outlet } from "react-router";
import { useAuthSync } from "../features/auth/hooks/auth-hooks";

/** Top of the route tree: listens for session events from any tab, then renders the matched page. */
export default function AuthRoot() {
  useAuthSync();
  return <Outlet />;
}
