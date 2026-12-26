
import { screens } from "./screens.js";

const viewport = document.querySelector("#stitch-screen");
const loading = document.querySelector("#route-loading");
const notice = document.querySelector("#operation-status");
const mobile = matchMedia("(max-width: 767px)");
const routes = new Set(["inicio", "pix", "boletos", "extrato", "conta", "cadastro", "endereco"]);
const aliases = {
  transferir: "pix", "pix-qr": "pix", boleto: "boletos", "extrato-completo": "extrato",
  estorno: "extrato", sessoes: "conta", "etapa-1": "cadastro",
};
let theme = "escuro";
let activeScreen;
let currentLoad;
let pendingInteraction;
let noticeTimeout;

try {
  if (localStorage.getItem("simubank.theme") === "claro") theme = "claro";
} catch {
  // The preview also works with browser storage disabled.
}

function route() {
  const hash = location.hash.slice(1);
  return routes.has(hash) ? hash : aliases[hash] ?? "inicio";
}

function message(text) {
  clearTimeout(noticeTimeout);
  notice.textContent = text;
  notice.hidden = false;
  noticeTimeout = setTimeout(() => { notice.hidden = true; }, 5200);
}

function pendingBackend(operation) {
  message(operation + " depende da integração com o backend. Nenhuma operação foi enviada.");
}

function showLoading() {
  loading.hidden = false;
  viewport.setAttribute("aria-busy", "true");
}

function stopLoading() {
  loading.hidden = true;
  viewport.removeAttribute("aria-busy");
}

async function display({ preserveScroll = false } = {}) {
  const page = route();
  const variant = [page, mobile.matches ? "celular" : "pc", theme].join(".");
  if (variant === activeScreen && !currentLoad) {
    runPendingInteraction();
    return;
  }
  currentLoad?.abort();
  const controller = new AbortController();
  currentLoad = controller;
  const delayed = setTimeout(showLoading, 140);
  const slow = setTimeout(() => {
    loading.querySelector("[data-loading-label]").textContent = "A tela ainda está carregando…";
  }, 1800);
  loading.querySelector("[data-loading-label]").textContent = "Carregando tela…";
  try {
    const screen = screens[variant];
    const [response, script] = await Promise.all([
      fetch("/telas/" + variant + ".html", { signal: controller.signal }),
      screen.module ? import(screen.module) : null,
    ]);
    if (!response.ok) throw Error("Screen unavailable");
    const html = await response.text();
    if (controller.signal.aborted) return;
    const template = document.createElement("template");
    template.innerHTML = html;
    const scrollY = window.scrollY;
    document.documentElement.classList.toggle("dark", theme === "escuro");
    document.documentElement.style.colorScheme = theme === "escuro" ? "dark" : "light";
    document.title = screen.title;
    document.body.className = screen.className;
    viewport.replaceChildren(template.content);
    script?.initializeStitchScreen();
    activeScreen = variant;
    window.scrollTo(0, preserveScroll ? scrollY : 0);
    runPendingInteraction();
  } catch (error) {
    if (controller.signal.aborted) return;
    viewport.innerHTML = '<main class="m-gutter-xl"><p role="status">Não foi possível carregar a tela.</p>'
      + '<button type="button" data-retry class="mt-gutter-md rounded-md bg-orange-vibrant px-gutter-md py-gutter-sm text-on-orange-vibrant">Tentar novamente</button></main>';
    activeScreen = undefined;
  } finally {
    clearTimeout(delayed);
    clearTimeout(slow);
    if (currentLoad === controller) {
      stopLoading();
      currentLoad = undefined;
    }
  }
}

function runPendingInteraction() {
  if (pendingInteraction === "estorno") {
    findButton("Estornos")?.click();
  }
  if (pendingInteraction === "agendar") {
    viewport.querySelector('[id^="tab-agendamentos-"]')?.click();
  }
  if (pendingInteraction === "pix-qr") {
    viewport.querySelector('[id^="pix-dest-"]')?.focus();
    message("O envio por QR Code depende da integração. Você pode informar a chave Pix aqui.");
  }
  pendingInteraction = undefined;
}

function findButton(label) {
  return [...viewport.querySelectorAll("button")].find((button) => button.textContent.trim() === label);
}

function navigate(page, interaction) {
  pendingInteraction = interaction;
  if (route() === page && location.hash === "#" + page) runPendingInteraction();
  else location.hash = page;
}

async function lookupPostalCode(button) {
  const suffix = button.id.endsWith("-m") ? "m" : "d";
  const input = document.getElementById("cep-input-" + suffix);
  const feedback = document.getElementById("cep-status-" + suffix);
  const cep = input.value.replace(/\D/g, "");
  const announce = (text) => {
    if (feedback) feedback.textContent = text;
    else message(text);
  };
  if (cep.length !== 8) {
    announce("Informe um CEP de oito dígitos.");
    input.focus();
    return;
  }

  button.disabled = true;
  button.setAttribute("aria-busy", "true");
  const originalContent = button.innerHTML;
  const spinner = setTimeout(() => {
    button.innerHTML = '<span class="stitch-spinner" aria-hidden="true"></span>' + originalContent;
    announce("Buscando ViaCEP…");
  }, 160);
  const slow = setTimeout(() => announce("A consulta ainda está em andamento…"), 1800);
  try {
    const response = await fetch("https://viacep.com.br/ws/" + cep + "/json/", {
      credentials: "omit",
      referrerPolicy: "no-referrer",
      signal: AbortSignal.timeout(8000),
    });
    if (!response.ok) throw Error("CEP lookup unavailable");
    const data = await response.json();
    if (!button.isConnected || input.value.replace(/\D/g, "") !== cep) return;
    if (data.erro) {
      announce("CEP não encontrado.");
      return;
    }
    function fill(prefix, value) {
      const field = document.getElementById(prefix + "-" + suffix);
      if (field) field.value = value ?? "";
    }
    fill("logradouro", data.logradouro);
    fill("bairro", data.bairro);
    fill("cidade", suffix === "m"
      ? [data.bairro, [data.localidade, data.uf].filter(Boolean).join("/")].filter(Boolean).join(" • ")
      : data.localidade);
    fill("uf", data.uf);
    announce("Endereço atualizado.");
  } catch {
    if (button.isConnected) announce("Endereço indisponível. Confira o CEP e tente novamente.");
  } finally {
    clearTimeout(spinner);
    clearTimeout(slow);
    button.disabled = false;
    button.removeAttribute("aria-busy");
    button.innerHTML = originalContent;
  }
}

function validatePreview(fieldIds, prompt, operation) {
  const input = fieldIds.map((id) => document.getElementById(id)).find((field) => field && !field.value.trim());
  if (input) {
    message(prompt);
    input.focus();
  } else {
    pendingBackend(operation);
  }
}

viewport.addEventListener("submit", (event) => {
  event.preventDefault();
  if (event.submitter?.id?.startsWith("send-pix-")) return;
  pendingBackend("O envio");
}, true);

viewport.addEventListener("click", (event) => {
  const target = event.target.closest("a,button");
  if (!target) return;
  const { id } = target;
  const label = target.textContent.trim().replace(/\s+/g, " ");
  const href = target.getAttribute("href");

  function intercept(action) {
    event.preventDefault();
    event.stopImmediatePropagation();
    action();
  }

  if (target.hasAttribute("data-retry")) {
    intercept(() => void display());
  } else if (id.startsWith("theme-toggle-")) {
    intercept(() => {
      theme = theme === "escuro" ? "claro" : "escuro";
      try { localStorage.setItem("simubank.theme", theme); } catch {}
      void display({ preserveScroll: true });
    });
  } else if (id.startsWith("btn-buscar-cep-")) {
    intercept(() => void lookupPostalCode(target));
  } else if (id.startsWith("send-pix-")) {
    intercept(() => {
      const suffix = id.slice("send-pix-".length);
      validatePreview(["pix-dest-" + suffix, "pix-amount-" + suffix],
        "Informe a chave Pix e o valor.", "O envio por Pix");
    });
  } else if (id.startsWith("pay-bill-")) {
    intercept(() => {
      const suffix = id.slice("pay-bill-".length);
      validatePreview(["barcode-input-" + suffix], "Informe a linha digitável.", "O pagamento do boleto");
    });
  } else if (id.startsWith("scan-qr-") || id.startsWith("scan-barcode-")) {
    intercept(() => message("A leitura ainda não está integrada. Você pode informar os dados no campo."));
  } else if (id.startsWith("delete-account-") || label === "Revogar" || label.startsWith("Solicitar alteração") || label === "Alterar dados") {
    intercept(() => pendingBackend("A alteração da conta"));
  } else if (id.startsWith("btn-next-1-")) {
    queueMicrotask(() => {
      const suffix = id.endsWith("-m") ? "m" : "d";
      const stepTwo = document.getElementById("panel-step-2-" + suffix);
      if (stepTwo && !stepTwo.hidden && !stepTwo.classList.contains("hidden")) navigate("endereco");
    });
  } else if (id.startsWith("btn-next-2-") || href === "#etapa-3") {
    intercept(() => pendingBackend("A abertura da conta"));
  } else if (label === "Transferir agora") {
    intercept(() => navigate("pix"));
  } else if (label === "Pix Copia e Cola") {
    intercept(() => viewport.querySelector('[id^="pix-dest-"]')?.focus());
  } else if (route() === "pix" && label.endsWith("arrow_forward")) {
    const key = [...target.querySelectorAll("p, span")].map((node) => node.textContent.trim())
      .find((value) => /^[^\s@]+@[^\s@]+\.[^\s@]+$|^\+55[\d\s()-]+$/.test(value));
    const field = viewport.querySelector('[id^="pix-dest-"]');
    if (key && field) {
      field.value = key;
      viewport.querySelector('[id^="pix-amount-"]')?.focus();
    }
  } else if (href === "#depositar" || href === "#apoiar") {
    intercept(() => pendingBackend(href === "#depositar" ? "O depósito" : "O link de apoio"));
  } else if (href === "#agendar") {
    intercept(() => navigate("inicio", "agendar"));
  } else if (href?.startsWith("#")) {
    const name = href.slice(1);
    const destination = aliases[name] ?? name;
    if (routes.has(destination)) intercept(() => navigate(destination, name === destination ? undefined : name));
  }
}, true);

window.addEventListener("hashchange", () => void display());
mobile.addEventListener("change", () => void display({ preserveScroll: true }));
void display();
