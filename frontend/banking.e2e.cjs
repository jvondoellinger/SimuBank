const { chromium } = require("playwright-core"),
  assert = require("node:assert/strict"),
  path = require("node:path");
const own = "00000000-1111-4222-8333-000000000000",
  dest = "12345678-1111-4222-8333-012345678900";
(async () => {
  const browser = await chromium.launch({
    channel: process.env.BROWSER_CHANNEL || "msedge",
    headless: true,
  });
  try {
    for (const width of [1366, 390]) {
      for (const theme of ["escuro", "claro"]) {
        const page = await browser.newPage({ viewport: { width, height: 850 } });
        page.setDefaultTimeout(6000);
        const errors = [],
          ops = [];
        let signedIn = true,
          payment,
          enabled = true,
          expired = false;
        let resume;
        const firstSession = new Promise((resolve) => { resume = resolve; });
        page.on("pageerror", (e) => {
          errors.push(e.message);
          console.log(e.message);
        });
        page.on("dialog", (d) => d.accept());
        await page.addInitScript((t) => {
          localStorage.setItem("simubank.theme", t);
          Object.defineProperty(navigator, "clipboard", {
            value: { writeText: async (v) => (window.copied = v) },
          });
        }, theme);
        await page.route("**/*", async (route) => {
          const r = route.request(),
            u = new URL(r.url()),
            p = u.pathname;
          if (u.hostname !== "localhost") {
            return route.fulfill({
              contentType: "image/svg+xml",
              body: '<svg xmlns="http://www.w3.org/2000/svg" width="240" height="240"></svg>',
            });
          }
          if (!p.startsWith("/api/")) {
            return route.fulfill({
              path: path.join(__dirname, "public", p === "/" ? "index.html" : p),
            });
          }
          if (p.endsWith("/sessions")) {
            await firstSession;
          }
          let body = r.postDataJSON();
          if (r.method() !== "GET") {
            ops.push([r.method(), p, body]);
          }
          if (!signedIn && (p.endsWith("/sessions") || p.endsWith("/refresh"))) {
            return route.fulfill({ status: 401, json: { code: "UNAUTHORIZED" } });
          }
          const fixtures = {
            "/api/authentication/sessions": [{ current: true }],
            "/api/clients/me": { fullName: "Pessoa Teste" },
            "/api/accounts/me": { id: own, phone: "00900000001", randomKey: "fe542860-07d7-4210-99a4-c085b7feb518", available: 5000, balance: 5000, reserved: 0 },
            "/api/payments/methods": { PIX: enabled, CARD: true, BOLETO: true },
            "/api/accounts/me/scheduled-payments": [
              {
                id: dest,
                status: "WAITING_ACTION",
                method: "PIX",
                amount: 300,
                dueAt: new Date().toISOString(),
              },
            ],
            "/api/statements": {
              items: [
                {
                  category: "PAYMENT",
                  referenceId: dest,
                  direction: "EXTERNAL_OUT",
                  method: "PIX",
                  status: "SUCCEEDED",
                  amount: 2030,
                  createdAt: new Date().toISOString(),
                },
              ],
              page: 0,
              total: 1,
            },
          };
          let json = p.endsWith("/history") ? [] : (fixtures[p] ?? {});
          if (r.method() === "POST" && (p.endsWith("/pix") || p.endsWith("/payments"))) {
            json = payment = {
              id: body.idempotencyKey,
              status: "PENDING",
              method: body.method || "PIX",
              amount: body.amount,
            };
          }
          if (p.startsWith("/api/payments/") && !p.endsWith("methods") && r.method() === "GET") {
            json = {
              ...payment,
              status: "REQUIRES_ACTION",
              qrCodeUrl: "https://payments.stripe.com/qr",
              copyPaste: "ABC123",
              expiresAt: new Date(Date.now() + (expired ? -60000 : 60000)).toISOString(),
              actionUrl: "https://payments.stripe.com/test",
            };
          }
          if (r.method() === "DELETE") {
            json = { ...payment, status: "CANCELED" };
          }
          await route.fulfill({ json });
        });
        const go = async (hash) => page.goto("http://localhost:3125/#" + hash);
        const click = async (sel) => page.locator(sel).first().click(),
          fill = async (n, v) => page.locator("[name=" + n + "]").fill(v);
        const submit = () => click("[data-operation] button[type=submit]");
        const btn = (name) => page.getByRole("button", { name, exact: true }).first().click();
        try {
          await go("inicio");
          const center = async (selector) => {
            const element = page.locator(selector);
            await element.waitFor();
            const rect = await element.boundingBox();
            assert.ok(Math.abs(rect.x + rect.width / 2 - width / 2) < 2);
            assert.ok(Math.abs(rect.y + rect.height / 2 - 425) < 30);
          };
          await center(".loading-brand");
          resume();
          await page.locator("#route-loading").waitFor({ state: "hidden" });
          assert.equal(await page.getByText("Estilo Jorge", { exact: false }).count(), 0);
          await click("[data-copy]");
          assert.equal(await page.evaluate(() => window.copied), "00900000001");

          await btn("Copiar chave aleatória");
          const myKey = await page.evaluate(() => window.copied);
          assert.equal(myKey, "fe542860-07d7-4210-99a4-c085b7feb518");
          await btn("Agendar");
          await page.selectOption("dialog select", "INTERNAL_TRANSFER");
          await fill("destination", "935.411.347-80");
          await fill("amount", "12,30");
          await fill("description", "teste");
          await fill("dueAt", new Date(Date.now() + 172800000).toISOString().slice(0, 16));
          await btn("Confirmar agendamento");
          await page.waitForSelector("dialog", { state: "detached" });
          assert.deepEqual(ops.at(-1)[2].recipient, { type: "CPF", value: "93541134780" });
          await btn("Continuar pagamento");
          await btn("Fechar");
          await click('a[href="#pix-qr"]');
          await fill("amount", "10,00");
          await submit();
          await btn("Atualizar situação");
          await page.waitForSelector(".pix-qr");
          await center("dialog");
          await click("dialog [data-copy]");
          assert.equal(await page.evaluate(() => window.copied), "ABC123");
          assert.equal(ops.at(-1)[2].recipient, undefined);
          await btn("Cancelar Pix");
          await btn("Manter Pix");
          await btn("Cancelar Pix");
          await btn("Confirmar cancelamento");
          await page.getByText("Pix • Cancelado").waitFor();
          await btn("Fechar");
          await click("[data-mode=send]");
          await page.selectOption("[name=recipientType]", "EMAIL");
          await fill("destination", "recipient@example.com");
          await fill("amount", "20,30");
          await submit();
          await page.waitForSelector("dialog");
          assert.deepEqual(ops.at(-1)[2].recipient, { type: "EMAIL", value: "recipient@example.com" });
          assert.equal(ops.at(-1)[2].amount, 2030);
          await btn("Fechar");
          await page.selectOption("[name=recipientType]", "RANDOM");
          await fill("destination", myKey);
          await fill("amount", "3,00");
          await submit();
          await page.getByText(/outro titular/).waitFor();
          const randomKey = "2b62c535-8192-42f8-b36b-0cca6428a1c4";
          await fill("destination", randomKey);
          await submit();
          await page.waitForSelector("dialog");
          assert.deepEqual(ops.at(-1)[2].recipient, { type: "RANDOM", value: randomKey });
          await btn("Fechar");
          await click("[data-mode=transfer]");
          await page.selectOption("[name=recipientType]", "PHONE");
          await fill("destination", "(00) 90000-0001");
          await fill("amount", "5");
          await submit();
          await page.getByText(/outro titular/).waitFor();
          await fill("destination", "(00) 90000-0002");
          await submit();
          await click("dialog button[type=submit]");
          await page.waitForSelector("dialog", { state: "detached" });
          await page.locator("[data-operation] [data-feedback]").getByText("Transferência concluída.").waitFor();
          assert.equal(ops.at(-1)[1], "/api/accounts/me/transfers");
          assert.ok(ops.at(-1)[2].reference);
          assert.deepEqual(ops.at(-1)[2].recipient, { type: "PHONE", value: "00900000002" });
          await go("extrato");
          await page
            .getByText(/Pix externo/)
            .first()
            .click();
          await btn("Consultar pagamento");
          await btn("Fechar");
          await go("boletos");
          await btn("Gerar boleto");
          await fill("amount", "18");
          await btn("Confirmar depósito");
          await page.getByText(/Boleto • Pendente/).waitFor();
          assert.equal(ops.at(-1)[2].method, "BOLETO");
          assert.equal(ops.at(-1)[2].direction, "DEPOSIT");
          await btn("Fechar");
          await go("inicio");
          await btn("Simular compra");
          await fill("amount", "7,20");
          await btn("Confirmar compra");
          await page.getByText(/Pix • Pendente/).waitFor();
          assert.equal(ops.at(-1)[2].direction, "PURCHASE");
          await btn("Fechar");
          await click('a[href="#transferir"]');
          await page.waitForSelector("[data-mode=transfer][aria-pressed=true]");
          await click("[data-mode=send]");
          await page.waitForSelector("[name=amount]");
          assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
          expired = true;
          await click("[data-mode=receive]");
          await fill("amount", "30,00");
          await submit();
          await btn("Atualizar situação");
          await page.getByText(/Código expirado/).waitFor();
          assert.equal(await page.locator(".pix-qr").count(), 0);
          await btn("Fechar");
          enabled = false;
          await go("inicio");
          await click('a[href="#pix-qr"]');
          await page.getByText(/Pix indisponível/).waitFor();
          await click("[data-mode=transfer]");
          await page.waitForSelector("[name=amount]");
          signedIn = false;
          await page.reload();
          await btn("Reenviar confirmação");
          await page.fill("dialog input[name=email]", "test@example.com");
          await btn("Enviar código");
          await page.fill("dialog input[name=code]", "12345678");
          await btn("Confirmar e-mail");
          await page.getByText(/E-mail confirmado/).waitFor();
          assert.equal(ops.at(-1)[1], "/api/users/email-verifications/confirm");
          await btn("Cancelar exclusão agendada");
          await btn("Enviar código");
          await page.fill("dialog input[name=code]", "12345678");
          await btn("Cancelar exclusão");
          await page.getByText(/Exclusão cancelada/).waitFor();
          assert.equal(ops.at(-1)[1], "/api/users/deletion/cancellation/confirm");
          assert.deepEqual(errors, []);
          console.log("OK", width, theme, ops.length);
        } catch (e) {
          console.log((await page.locator("body").innerText()).slice(-550));
          throw e;
        }
        await page.close();
      }
    }
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
