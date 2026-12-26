const productionApiOrigin = "https://simubank-api-5g21.onrender.com";
const sessionPath = "/api/authentication/sessions";

function jsonError(status, code) {
  return Response.json({ code }, { status, headers: { "Cache-Control": "no-store" } });
}

export function privatePath(pathname) {
  const path = decodeURIComponent(pathname).replace(/[/\\]+/g, "/").toLowerCase();
  if (/^\/telas\/(login|cadastro|boas-vindas)\.(pc|celular)\.(claro|escuro)(?:\.html)?$/.test(path)) return false;
  return path === "/telas" || path.startsWith("/telas/");
}

export async function forwardApi(request, apiOrigin = productionApiOrigin) {
  const url = new URL(request.url);
  const read = request.method === "GET" || request.method === "HEAD";
  if (!read && !["POST", "PUT", "DELETE"].includes(request.method)) {
    return jsonError(405, "METHOD_NOT_ALLOWED");
  }
  if (!read && request.headers.get("Origin") !== url.origin) {
    return jsonError(403, "ACCESS_DENIED");
  }
  const upstream = new URL(apiOrigin);
  upstream.pathname = url.pathname;
  upstream.search = url.search;
  if ([sessionPath, "/api/authentication/refresh", "/api/authentication/logout"].includes(url.pathname)
    && !request.headers.has("Cookie")) return jsonError(401, "INVALID_TOKEN");
  const headers = new Headers({ Accept: "application/json" });
  for (const key of ["Content-Type", "Origin", "Cookie"]) {
    const value = request.headers.get(key);
    if (value) headers.set(key, value);
  }
  try {
    const options = {
      method: request.method,
      headers,
      redirect: "manual",
      signal: AbortSignal.timeout(25_000),
    };
    if (!read && request.body) {
      options.body = request.body;
      options.duplex = "half";
    }
    const result = await fetch(upstream, options);
    if (result.status >= 300 && result.status < 400) return jsonError(502, "API_UNAVAILABLE");
    const responseHeaders = new Headers({ "Cache-Control": "no-store" });
    for (const key of ["Content-Type", "Retry-After"]) {
      const value = result.headers.get(key);
      if (value) responseHeaders.set(key, value);
    }
    const cookies = typeof result.headers.getAll === "function"
      ? result.headers.getAll("Set-Cookie") : result.headers.getSetCookie();
    for (const cookie of cookies) responseHeaders.append("Set-Cookie", cookie);
    return new Response(result.body, { status: result.status, headers: responseHeaders });
  } catch {
    return jsonError(503, "API_UNAVAILABLE");
  }
}

export async function authorizeScreen(request, apiOrigin = productionApiOrigin) {
  const headers = new Headers();
  const cookies = request.headers.get("Cookie");
  if (!cookies) return denyScreen(request);
  headers.set("Cookie", cookies);
  const response = await forwardApi(new Request(new URL(sessionPath, request.url), { headers }), apiOrigin);
  if (response.ok) {
    try {
      const sessions = await response.json();
      if (Array.isArray(sessions) && sessions.some((session) => session?.current === true)) return null;
    } catch {}
    return jsonError(503, "API_UNAVAILABLE");
  }
  await response.body?.cancel();
  if (response.status === 401 || response.status === 403) return denyScreen(request);
  return jsonError(503, "API_UNAVAILABLE");
}

function denyScreen(request) {
  if (request.headers.get("Sec-Fetch-Mode") === "navigate"
    || request.headers.get("Accept")?.includes("text/html")) {
    return new Response(null, {
      status: 303,
      headers: { Location: "/#login", "Cache-Control": "no-store" },
    });
  }
  return jsonError(401, "INVALID_TOKEN");
}

export default {
  async fetch(request, env) {
    const { pathname } = new URL(request.url);
    try {
      const path = decodeURIComponent(pathname);
      if (path.startsWith("/api/")) return forwardApi(request, env.SIMUBANK_API_ORIGIN);
      if (!privatePath(pathname)) return env.ASSETS.fetch(request);
      const denied = await authorizeScreen(request, env.SIMUBANK_API_ORIGIN);
      if (denied) return denied;
      const asset = await env.ASSETS.fetch(request);
      const response = new Response(asset.body, asset);
      response.headers.set("Cache-Control", "private, no-store");
      return response;
    } catch {
      return jsonError(400, "INVALID_REQUEST");
    }
  },
};
