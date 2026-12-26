import { app } from "@azure/functions";
import { handle } from "../config.ts";
import { clientIp } from "../handler.ts";

// POST /api/enquiries on the storefront's own origin (Static Web Apps managed functions)
app.http("enquiries", {
  methods: ["POST"],
  authLevel: "anonymous",
  route: "enquiries",
  handler: async (request, context) => {
    let body: unknown;
    try {
      body = await request.json();
    } catch {
      body = null;
    }
    const result = await handle(
      body,
      clientIp(request.headers.get("x-forwarded-for")),
      { info: context.log, warn: context.warn, error: context.error },
    );
    return {
      status: result.status,
      jsonBody: result.body,
      headers: result.headers,
    };
  },
});
