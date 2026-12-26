
import { createServer } from "node:http";
import { open } from "node:fs/promises";
import { extname, resolve, sep } from "node:path";
import { fileURLToPath } from "node:url";
import { Readable } from "node:stream";
import { authorizeScreen, forwardApi, privatePath } from "./public/_worker.js";

const root = fileURLToPath(new URL("./public", import.meta.url));
const types = {
  ".html": "text/html; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "text/javascript; charset=utf-8",
  ".jpg": "image/jpeg",
  ".woff2": "font/woff2",
  ".txt": "text/plain; charset=utf-8",
};

function cachePolicy(pathname) {
  if (!pathname.startsWith("/assets/")) return "no-cache";
  if (/\/(?:[a-f0-9]{12}\.js|simubank-[a-f0-9]{12}\.jpg)$/.test(pathname)) {
    return "public, max-age=31536000, immutable";
  }
  return "public, max-age=3600, must-revalidate";
}

const server = createServer(async (request, response) => {
  let pathname;
  let url;
  try {
    url = new URL(request.url, "http://" + request.headers.host);
    pathname = decodeURIComponent(url.pathname);
  } catch {
    response.writeHead(400).end();
    return;
  }

  const protectedScreen = privatePath(url.pathname);
  if (pathname.startsWith("/api/") || protectedScreen) {
    const headers = new Headers();
    for (const [key, value] of Object.entries(request.headers)) {
      if (value !== undefined) headers.set(key, Array.isArray(value) ? value.join(", ") : value);
    }
    const hasBody = !["HEAD", "GET"].includes(request.method);
    const incoming = new Request(url, { method: request.method, headers,
      ...(hasBody ? { duplex: "half", body: Readable.toWeb(request) } : {}) });
    const upstream = process.env.SIMUBANK_API_ORIGIN;
    const result = protectedScreen ? await authorizeScreen(incoming, upstream) : await forwardApi(incoming, upstream);
    if (result) {
      const outgoing = Object.fromEntries(result.headers);
      const cookies = result.headers.getSetCookie();
      if (cookies.length) outgoing["set-cookie"] = cookies;
      response.writeHead(result.status, outgoing);
      if (result.body) Readable.fromWeb(result.body).pipe(response);
      else response.end();
      return;
    }
  }

  if (request.method !== "GET" && request.method !== "HEAD") {
    response.writeHead(405, { Allow: "GET, HEAD" }).end();
    return;
  }
  if (pathname === "/_worker.js") {
    response.writeHead(404).end();
    return;
  }

  const file = resolve(root, "." + (pathname === "/" ? "/index.html" : pathname));
  const type = types[extname(file)];
  if (!file.startsWith(root + sep) || !type) {
    response.writeHead(404).end();
    return;
  }

  let handle;
  try {
    handle = await open(file, "r");
    const info = await handle.stat();
    if (!info.isFile()) {
      await handle.close();
      response.writeHead(404).end();
      return;
    }

    const etag = '"' + info.size.toString(16) + "-" + Math.floor(info.mtimeMs).toString(16) + '"';
    const headers = {
      "Cache-Control": protectedScreen ? "private, no-store" : cachePolicy(pathname),
      "Content-Type": type,
      "X-Content-Type-Options": "nosniff",
      ETag: etag,
    };
    if (request.headers["if-none-match"]?.split(",").some((value) => value.trim() === etag || value.trim() === "*")) {
      await handle.close();
      response.writeHead(304, headers).end();
      return;
    }

    response.writeHead(200, { ...headers, "Content-Length": info.size });
    if (request.method === "HEAD") {
      await handle.close();
      response.end();
    } else {
      const stream = handle.createReadStream();
      stream.on("error", () => response.destroy());
      response.on("close", () => stream.destroy());
      stream.pipe(response);
    }
  } catch (error) {
    if (handle) await handle.close();
    if (response.headersSent) response.destroy();
    else response.writeHead(error.code === "ENOENT" ? 404 : 500).end();
  }
});

const port = Number(process.env.SIMUBANK_FRONTEND_PORT || 3000);
server.listen(port, "127.0.0.1", () => {
  console.log("SimuBank frontend — http://127.0.0.1:" + server.address().port);
});
