import { api, ApiError, currentSessions, errorMessage, logout, paths } from "./api.js?v=5";
import { wirePublicScreen } from "./public-auth.js?v=5";
import { wireScreen } from "./screens-live.js?v=5";
import { confirm, esc, noticeMessage, query, secondaryStyle } from "./ui.js?v=5";

const viewport = document.querySelector("#stitch-screen");
const loading = document.querySelector("#route-loading");
const phone = matchMedia("(max-width: 767px)");
const publicViews = new Set(["login", "cadastro", "boas-vindas"]);
const views = new Set(["inicio", "pix", "boletos", "extrato", "conta", "endereco"]);
const aliases = {
  transferir: "pix", "pix-qr": "pix", agendar: "inicio", boleto: "boletos", "extrato-completo": "extrato",
  estorno: "extrato", sessoes: "conta",
};
const titles = {
  inicio: "Tela inicial", pix: "Pix e transferências", boletos: "Pagamento de boletos",
  extrato: "Extrato", conta: "Conta e sessões", endereco: "Criar conta e endereço",
  login: "Entrar na conta", cadastro: "Criar seu usuário", "boas-vindas": "Boas-vindas",
};
const bodyStyle = "bg-light-surface dark:bg-dark-surface text-light-on-surface dark:text-dark-on-surface font-body antialiased transition-colors duration-surface-enter ease-surface-enter";

let theme = "escuro";
let session = false;
let checking = true;
let currentLoad;
let loginMessage = "";
let addressHint = "";
let enrollment;
const sessionChannel = typeof BroadcastChannel === "function" ? new BroadcastChannel("simubank-auth") : null;
try { if (localStorage.getItem("simubank.theme") === "claro") theme = "claro"; } catch {}

function setLocation(page) {
  history.replaceState(null, "", "#" + page);
}

function applyTheme() {
  document.documentElement.classList.toggle("dark", theme === "escuro");
  document.documentElement.style.colorScheme = theme === "escuro" ? "dark" : "light";
  document.body.className = bodyStyle;
}

function toggleTheme() {
  theme = theme === "escuro" ? "claro" : "escuro";
  try { localStorage.setItem("simubank.theme", theme); } catch {}
  void display();
}

function lock(message = "") {
  session = false;
  checking = false;
  enrollment = undefined;
  loginMessage = message;
  currentLoad?.abort();
  viewport.replaceChildren();
  noticeMessage("");
  setLocation("login");
  void display();
}

function signOut() {
  confirm("Sair do SimuBank", "Encerrar a sessão deste dispositivo?", "Sair", async () => {
    try { await logout(); }
    catch (error) { if (error.status !== 401) throw error; }
  }, () => {
    sessionChannel?.postMessage("signed-out");
    lock();
  });
}

async function optional(path, signal) {
  try { return await api(path, { signal }); }
  catch (error) { if (error.status === 404) return null; throw error; }
}

function publicContext() {
  return {
    email: addressHint,
    message: loginMessage,
    rememberRegistration(data) {
      enrollment = data;
      addressHint = data.email;
    },
    onVerified(email) {
      addressHint = email;
      loginMessage = "E-mail confirmado. Entre com sua senha.";
      setLocation("login");
      void display();
    },
    onLogin(email) {
      if (enrollment?.email.toLowerCase() !== email.toLowerCase()) enrollment = undefined;
      session = true;
      addressHint = "";
      loginMessage = "";
      setLocation("inicio");
      void display();
    },
  };
}

async function display() {
  if (checking) return;
  currentLoad?.abort();
  document.querySelector("dialog.simubank-dialog")?.remove();
  const controller = new AbortController();
  currentLoad = controller;
  const { signal } = controller;
  const raw = location.hash.slice(1);
  const authenticated = session;
  const wanted = aliases[raw] ?? (views.has(raw) ? raw : "inicio");
  const initial = !viewport.firstElementChild;
  loading.toggleAttribute("data-initial", initial);
  loading.removeAttribute("data-slow");
  loading.hidden = !initial;
  viewport.setAttribute("aria-busy", "true");
  const label = query(loading, "[data-loading-label]");
  label.textContent = "Carregando…";
  const delayed = setTimeout(() => {
    if (!signal.aborted) loading.hidden = false;
  }, 200);
  const slow = setTimeout(() => {
    if (signal.aborted) return;
    loading.setAttribute("data-slow", "");
    label.textContent = "A conexão está demorando um pouco mais.";
  }, 4000);

  try {
    let page;
    let context;
    if (authenticated) {
      const [sessions, client, account] = await Promise.all([
        currentSessions({ signal }), optional(paths.client, signal), optional(paths.account, signal),
      ]);
      if (signal.aborted) return;
      page = client ? (wanted === "endereco" ? "inicio" : wanted) : "endereco";
      if (client) enrollment = undefined;
      context = { client, account, sessions, signal, signOut, enrollment,
        interaction: raw, refresh: () => void display() };
    } else {
      page = publicViews.has(raw) ? raw : "login";
      context = publicContext();
    }
    const variant = [page, phone.matches ? "celular" : "pc", theme].join(".");
    const response = await fetch("/telas/" + variant + ".html", {
      credentials: "same-origin", cache: "no-store", signal,
    });
    if (authenticated && [401, 403].includes(response.status)) {
      lock("Entre novamente para continuar.");
      return;
    }
    if (!response.ok || response.redirected && !new URL(response.url).pathname.startsWith("/telas/")) {
      throw new ApiError(response.status >= 400 ? response.status : 502, "API_UNAVAILABLE");
    }
    const html = await response.text();
    if (signal.aborted || authenticated !== session) return;
    const template = document.createElement("template");
    template.innerHTML = html;
    if (authenticated) wireScreen(template.content, page, context);
    else wirePublicScreen(template.content, page, context);

    applyTheme();
    document.title = titles[page] + " — SimuBank";
    viewport.replaceChildren(template.content);
    if (raw !== page && !(page === "pix" && aliases[raw] === "pix")) setLocation(page);
    window.scrollTo(0, 0);
  } catch (error) {
    if (signal.aborted) return;
    if (authenticated && [401, 403].includes(error.status)) {
      lock("Entre novamente para continuar.");
      return;
    }
    viewport.innerHTML = `<main class="m-gutter-xl"><p role="status">${esc(errorMessage(error))}</p>
      <button type="button" data-retry class="mt-gutter-md ${secondaryStyle}">Tentar novamente</button>
      ${authenticated ? `<button type="button" data-exit class="mt-gutter-md ${secondaryStyle}">Sair</button>` : ""}</main>`;
    query(viewport, "[data-retry]").onclick = () => void display();
    const exit = query(viewport, "[data-exit]");
    if (exit) exit.onclick = signOut;
  } finally {
    clearTimeout(delayed);
    clearTimeout(slow);
    if (currentLoad === controller) {
      viewport.removeAttribute("aria-busy");
      loading.hidden = true;
    }
  }
}

viewport.addEventListener("click", (event) => {
  if (event.target.closest('[id^="theme-toggle-"]')) toggleTheme();
  const link = event.target.closest('a[href^="#"]');
  if (!link || link.getAttribute("aria-disabled") === "true") return;
  if (!session && !publicViews.has(link.getAttribute("href").slice(1))) {
    event.preventDefault();
    setLocation("login");
    void display();
  }
});
viewport.addEventListener("submit", (event) => {
  event.preventDefault();
});
window.addEventListener("hashchange", () => void display());
phone.addEventListener("change", () => void display());
window.addEventListener("simubank-session-lost", () => {
  if (session) lock("Sua sessão expirou. Entre novamente.");
});
sessionChannel?.addEventListener("message", (event) => {
  if (event.data === "signed-out" && session) lock();
});

function checkVisibleSession() {
  if (!session || document.visibilityState !== "visible") return;
  void currentSessions().catch((error) => {
    if ([401, 403].includes(error.status) && session) lock("Sua sessão expirou. Entre novamente.");
  });
}
document.addEventListener("visibilitychange", checkVisibleSession);
setInterval(checkVisibleSession, 60_000);
window.addEventListener("pagehide", (event) => {
  if (event.persisted && session) {
    currentLoad?.abort();
    document.querySelector("dialog.simubank-dialog")?.remove();
    viewport.replaceChildren();
  }
});
window.addEventListener("pageshow", (event) => {
  if (event.persisted && session) void display();
});

applyTheme();
loading.hidden = false;
viewport.setAttribute("aria-busy", "true");
query(loading, "[data-loading-label]").textContent = "Verificando sessão…";
void (async () => {
  try {
    await currentSessions();
    session = true;
  } catch (error) {
    loginMessage = error.status === 401 ? "" : errorMessage(error);
  } finally {
    checking = false;
    void display();
  }
})();
