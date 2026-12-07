import { api } from "../../../lib/api/client";
import type { DashboardSummary, DashboardSummaryResponse } from "../types";

export const getDashboardSummary = (): Promise<DashboardSummary> =>
  api.get<DashboardSummaryResponse>("/dashboard/summary");
