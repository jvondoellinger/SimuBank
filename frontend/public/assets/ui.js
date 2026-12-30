import { errorMessage } from "./api.js?v=5";

const replacements = { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" };
const currency = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
const dateFormat = new Intl.DateTimeFormat("pt-BR", { dateStyle: "short", timeStyle: "short" });
const panelStyle = "rounded-lg bg-light-surface-container-low dark:bg-dark-surface-container-low border border-light-outline-variant dark:border-dark-outline-variant p-gutter-md";
export const muted = "text-light-on-surface-variant dark:text-dark-on-surface-variant";
export const fieldStyle = "w-full rounded-md border border-light-outline-variant dark:border-dark-outline-variant bg-light-surface-container dark:bg-dark-surface-container px-gutter-md py-gutter-sm font-body text-body-md";
export const primaryStyle = "rounded-md bg-orange-vibrant text-on-orange-vibrant px-gutter-md py-gutter-sm font-label text-label-lg";
export const secondaryStyle = "rounded-md bg-light-surface-container-high dark:bg-dark-surface-container-high border border-light-outline-variant dark:border-dark-outline-variant px-gutter-md py-gutter-sm font-label text-label-md";
const notice = document.querySelector("#operation-status");
let timer;
export let showBalance = true;

export function esc(value) {
  return String(value ?? "").replace(/[&<>"']/g, (character) => replacements[character]);
}
export function brl(cents) {
  return Number.isSafeInteger(cents) ? currency.format(cents / 100) : "—";
}
export function dateTime(value) {
  const time = new Date(value);
  return value && Number.isFinite(time.valueOf()) ? dateFormat.format(time) : "—";
}
export function icon(name) {
  return `<span class="material-symbols-outlined" aria-hidden="true">${esc(name)}</span>`;
}
export function noticeMessage(message) {
  clearTimeout(timer);
  notice.textContent = message;
  notice.hidden = !message;
  if (message) timer = setTimeout(() => { notice.hidden = true; notice.textContent = ""; }, 5200);
}
export function query(root, selector) {
  return root.querySelector(selector);
}
export function all(root, selector) {
  return [...root.querySelectorAll(selector)];
}
export function setText(element, value) {
  if (element) element.textContent = value;
}
export function buttonNamed(root, label) {
  return all(root, "button").find((button) => button.textContent.trim() === label);
}
export function unavailable(control, reason) {
  if (!control) return;
  control.title = reason;
  control.setAttribute("aria-disabled", "true");
  if (control.matches("button,input,select")) control.disabled = true;
  if (control.matches("a")) {
    control.removeAttribute("href");
    control.setAttribute("role", "link");
  }
}
export function hideBalance(root) {
  for (const element of all(root, "[data-private-amount]")) {
    element.textContent = showBalance ? element.dataset.privateAmount : "••••••";
  }
  for (const button of all(root, '[id^="toggle-balance-"]')) {
    button.setAttribute("aria-pressed", String(!showBalance));
    setText(query(button, ".material-symbols-outlined"), showBalance ? "visibility" : "visibility_off");
  }
}
export function amount(element, value) {
  if (!element) return;
  element.dataset.privateAmount = value;
  element.textContent = showBalance ? value : "••••••";
}
export function bindBalance(root) {
  for (const button of all(root, '[id^="toggle-balance-"]')) {
    button.onclick = () => {
      showBalance = !showBalance;
      hideBalance(root);
    };
  }
  hideBalance(root);
}

export function dialog(title, content) {
  document.querySelector("dialog.simubank-dialog")?.remove();
  const element = document.createElement("dialog");
  element.className = "simubank-dialog " + panelStyle;
  element.setAttribute("aria-labelledby", "dialog-heading");
  element.innerHTML = `<header class="flex items-center justify-between gap-gutter-md mb-gutter-md">
    <h2 id="dialog-heading" class="font-headline text-title-lg">${esc(title)}</h2>
    <button type="button" class="${secondaryStyle}" aria-label="Fechar" data-close-dialog>${icon("close")}</button></header>${content}`;
  document.body.append(element);
  query(element, "[data-close-dialog]").onclick = () => element.close();
  element.addEventListener("close", () => element.remove());
  element.showModal();
  return element;
}

export const feedback = '<p class="font-body text-body-md" role="status" data-feedback></p>';
export function field(label, name, type = "text", extra = "") {
  return `<label class="flex flex-col gap-gutter-xs font-label text-label-md">${esc(label)}
    <input class="${fieldStyle}" name="${esc(name)}" type="${type}" required ${extra}>
  </label>`;
}
export function submitButton(label) {
  return `<button class="${primaryStyle}" type="submit">${esc(label)}</button>`;
}

export function bindForm(form, operation, complete = () => {}) {
  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    if (form.getAttribute("aria-busy") === "true") return;
    const values = Object.fromEntries(new FormData(form));
    const controls = [...form.elements].filter((control) => !control.disabled);
    const button = event.submitter ?? query(form, 'button[type="submit"]');
    const status = query(form, "[data-feedback]");
    const text = button.innerHTML;
    form.setAttribute("aria-busy", "true");
    controls.forEach((control) => { control.disabled = true; });
    setText(status, "");
    const spinning = setTimeout(() => {
      button.innerHTML = '<span class="stitch-spinner" aria-hidden="true"></span> ' + text;
      setText(status, "Processando…");
    }, 150);
    const slow = setTimeout(() => setText(status, "A operação ainda está em andamento…"), 1800);
    let outcome;
    let error;
    try {
      outcome = await operation(values);
    } catch (failure) {
      error = failure;
    } finally {
      clearTimeout(spinning);
      clearTimeout(slow);
      form.removeAttribute("aria-busy");
      controls.forEach((control) => { control.disabled = false; });
      button.innerHTML = text;
      setText(status, "");
    }
    if (!form.isConnected) return;
    try {
      if (error) throw error;
      await complete(outcome, form);
    } catch (failure) {
      setText(status, errorMessage(failure));
    }
  });
}

export function confirm(title, detail, label, callback, complete) {
  const panel = dialog(title, `<form class="flex flex-col gap-gutter-md"><p>${esc(detail)}</p>
    ${submitButton(label)}${feedback}</form>`);
  bindForm(query(panel, "form"), callback, (result) => {
    panel.close();
    complete(result);
  });
}

export function bindCopy(root, value) {
  const button = query(root, "[data-copy]");
  const message = query(root, "[data-copy-status]");
  button.onclick = async () => {
    try {
      await navigator.clipboard.writeText(value);
      setText(message, "Copiado.");
    } catch {
      const input = query(root, "[data-copy-value]");
      input.focus();
      input.select();
      setText(message, "Selecione e copie o texto acima.");
    }
  };
}

export function recipientFields() {
  return `<div class="flex flex-col gap-gutter-sm">
    <label class="flex flex-col gap-gutter-xs font-label text-label-md">Identificar destinatário por
      <select name="recipientType" class="${fieldStyle}">
        <option value="CPF">CPF</option>
        <option value="EMAIL">E-mail</option>
        <option value="PHONE">Telefone</option>
        <option value="RANDOM">Chave aleatória</option>
      </select>
    </label>
    ${field("Destinatário", "destination", "text", 'autocomplete="off" autocapitalize="none" spellcheck="false"')}
  </div>`;
}

export function bindRecipientFields(form) {
  const { recipientType, destination } = form.elements;
  const formats = {
    CPF: ["000.000.000-00", "numeric", 14],
    EMAIL: ["nome@exemplo.com", "email", 254],
    PHONE: ["(00) 90000-0000", "tel", 15],
    RANDOM: ["Cole a chave aleatória", "text", 36],
  };
  function configure() {
    const [example, mode, length] = formats[recipientType.value];
    destination.value = "";
    destination.type = mode === "numeric" ? "text" : mode;
    destination.inputMode = mode;
    destination.placeholder = example;
    destination.maxLength = length;
    setText(query(form, "[data-feedback]"), "");
  }
  recipientType.onchange = configure;
  form.onreset = () => queueMicrotask(configure);
  configure();
}
