/**
 * Local stand-in for the Functions host: serves the same handler at POST /api/enquiries on :7071,
 * so dev needs no Azure Functions Core Tools. `npm run dev` (Node runs the TypeScript directly);
 * Astro's dev server proxies /api here (astro.config.mjs). In Docker it's the enquiries service in
 * compose.yaml, against Azurite and Mailpit.
 */
import { createServer } from "node:http";
import { handle } from "./config.ts";
import { clientIp } from "./handler.ts";

const PORT = Number(process.env.PORT ?? 7071);
const MAX_BYTES = 64 * 1024;

createServer(async (request, response) => {
  if (request.method !== "POST" || request.url !== "/api/enquiries") {
    response.writeHead(404).end();
    return;
  }
  let raw = "";
  for await (const chunk of request) {
    raw += chunk;
    if (raw.length > MAX_BYTES) {
      response.writeHead(413).end();
      return;
    }
  }
  let body: unknown = null;
  try {
    body = JSON.parse(raw);
  } catch {
    // handled as a bad request below
  }
  const forwarded = request.headers["x-forwarded-for"];
  // the Functions host turns a throw into a 500; do the same rather than stop the server
  const result = await handle(
    body,
    clientIp(
      (Array.isArray(forwarded) ? forwarded[0] : forwarded) ??
        request.socket.remoteAddress ??
        null,
    ),
    console,
  ).catch((error: unknown) => {
    console.error(error);
    return { status: 500, body: {}, headers: {} };
  });
  response.writeHead(result.status, result.headers);
  response.end(JSON.stringify(result.body));
}).listen(PORT, () => {
  console.info(
    `Enquiries dev server on http://localhost:${PORT}/api/enquiries`,
  );
});
