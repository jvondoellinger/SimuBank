
import { createServer } from "node:http";
import { open } from "node:fs/promises";
import { extname, resolve, sep } from "node:path";
import { fileURLToPath } from "node:url";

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
  if (request.method !== "GET" && request.method !== "HEAD") {
    response.writeHead(405, { Allow: "GET, HEAD" }).end();
    return;
  }

  let pathname;
  try {
    pathname = decodeURIComponent(new URL(request.url, "http://localhost").pathname);
  } catch {
    response.writeHead(400).end();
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
      "Cache-Control": cachePolicy(pathname),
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
