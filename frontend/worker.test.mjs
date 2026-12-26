import assert from "node:assert/strict";
import { test } from "node:test";
import worker from "./public/_worker.js";

const origin = "https://simubank-web.pages.dev";
const backend = "https://simubank-api-5g21.onrender.com";
const screen = "/telas/extrato.pc.escuro.html";

function environment() {
  return { ASSETS: { fetch: () => new Response("Private screen", {
    headers: { "Cache-Control": "public, max-age=60" },
  }) } };
}

test("anonymous navigation is sent to login instead of receiving a screen", async () => {
  const response = await worker.fetch(new Request(origin + screen, {
    headers: { "Sec-Fetch-Mode": "navigate" },
  }), environment());
  assert.equal(response.status, 303);
  assert.equal(response.headers.get("Location"), "/#login");
  assert.equal(await response.text(), "");
});

test("a session cookie only grants access after the backend verifies it", async (context) => {
  const headers = { Cookie: "__Host-access=session" };
  const remote = context.mock.method(globalThis, "fetch", async () => new Response(null, { status: 401 }));
  const denied = await worker.fetch(new Request(origin + screen, { headers }), environment());
  assert.equal(denied.status, 401);
  remote.mock.mockImplementation(async (url, options) => {
    assert.equal(url.href, backend + "/api/authentication/sessions");
    assert.equal(options.headers.get("Cookie"), headers.Cookie);
    return Response.json([{ current: true }]);
  });
  const admitted = await worker.fetch(new Request(origin + screen, { headers }), environment());
  assert.equal(admitted.headers.get("Cache-Control"), "private, no-store");
  assert.equal(await admitted.text(), "Private screen");
});

test("an unexpected successful upstream response keeps the screen locked", async (context) => {
  context.mock.method(globalThis, "fetch", async () => new Response("<h1>Manutenção</h1>"));
  const response = await worker.fetch(new Request(origin + screen, {
    headers: { Cookie: "__Host-access=session" },
  }), environment());
  assert.equal(response.status, 503);
});

test("login response keeps both HttpOnly cookies and is never cached", async (context) => {
  const access = "__Host-access=session; HttpOnly; Secure; SameSite=Lax; Path=/";
  const refresh = "__Host-refresh=refresh; HttpOnly; Secure; SameSite=Lax; Path=/";
  context.mock.method(globalThis, "fetch", async (url, options) => {
    assert.equal(url.href, backend + "/api/authentication/login");
    assert.equal(options.headers.get("Origin"), origin);
    assert.equal(options.redirect, "manual");
    const headers = new Headers({ "Content-Type": "application/json" });
    headers.append("Set-Cookie", access);
    headers.append("Set-Cookie", refresh);
    // Cloudflare provides getAll('Set-Cookie'); Node provides getSetCookie().
    headers.getAll = (name) => name === "Set-Cookie" ? [access, refresh] : [];
    return new Response("{}", { headers });
  });
  const response = await worker.fetch(new Request(origin + "/api/authentication/login", {
    method: "POST", headers: { Origin: origin, "Content-Type": "application/json" }, body: "{}",
  }), environment());
  assert.equal(response.status, 200);
  assert.deepEqual(response.headers.getSetCookie(), [access, refresh]);
  assert.equal(response.headers.get("Cache-Control"), "no-store");
});

test("a different Origin cannot submit operations through the frontend", async (context) => {
  const remote = context.mock.method(globalThis, "fetch", async () => Response.json({}));
  const response = await worker.fetch(new Request(origin + "/api/payments", {
    method: "POST", headers: { Origin: "https://example.invalid" }, body: "{}",
  }), environment());
  assert.equal(response.status, 403);
  assert.equal(remote.mock.callCount(), 0);
});

test("only the designated Stitch authentication screens are public", async () => {
  for (const page of ["login", "cadastro", "boas-vindas"]) {
    const response = await worker.fetch(new Request(origin + "/telas/" + page + ".pc.escuro.html"), environment());
    assert.equal(response.status, 200);
  }
  const banking = await worker.fetch(new Request(origin + "/telas/endereco.pc.escuro.html"), environment());
  assert.equal(banking.status, 401);
});
