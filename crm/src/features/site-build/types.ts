/** What the API says about the website's builds (`GET /site/build`). */
export type SiteBuildState = "IDLE" | "WAITING" | "BUILDING" | "UNKNOWN";

export interface SiteBuildResponse {
  /** false where publishing isn't set up (local development): the rest is empty */
  enabled: boolean;
  state: SiteBuildState;
  /** when the last build finished going live */
  lastPublishedAt: string | null;
  /** when the last build was asked for (a change, a merge, "Publish changes now") */
  lastRequestedAt: string | null;
  /** while changes are waiting: about when the build starts */
  publishesAt: string | null;
}

export interface PublishResponse {
  requestedAt: string;
}
