import { api } from "../../../lib/api/client";
import type { PublishResponse, SiteBuildResponse } from "../types";

export const getSiteBuild = () => api.get<SiteBuildResponse>("/site/build");

/** Builds the website straight away, cancelling a build that's still waiting. */
export const publishSite = () => api.post<PublishResponse>("/site/build");
