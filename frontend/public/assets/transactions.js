import { amountInCents, api, errorMessage, idempotencyKey, paths, post } from "./api.js?v=2";
import {
  all, amount, bindForm, brl, confirm, dateTime, dialog, esc, feedback, field, fieldStyle,
  icon, muted, noticeMessage, primaryStyle, query, secondaryStyle, setText, submitButton,
} from "./ui.js?v=2";

const methods = {
  PIX: "Pix", BOLETO: "Boleto", CREDIT_CARD: "Cartão de crédito", DEBIT_CARD: "Cartão de débito",
  CARD: "Cartão", APPLE_PAY: "Apple Pay", GOOGLE_PAY: "Google Pay",
  DYNAMIC_CHECKOUT: "Outros métodos", INTERNAL_TRANSFER: "Transferência interna",
};
const states = {
  PENDING: "Pendente", REQUIRES_ACTION: "Aguardando ação", PROCESSING: "Em processamento",
  SUCCEEDED: "Liquidado", FAILED: "Falhou", CANCELED: "Cancelado", REFUND_PENDING: "Estorno pendente",
  PARTIALLY_REFUNDED: "Estorno parcial", REFUNDED: "Estornado", DISPUTED: "Em disputa",
  REVIEW_REQUIRED: "Em análise", SCHEDULED: "Agendado", DISPATCHED: "Enviado",
  WAITING_ACTION: "Aguardando ação", COMPLETED: "Concluído",
};
const card = "rounded-md border border-light-outline-variant dark:border-dark-outline-variant bg-light-surface-container dark:bg-dark-surface-container p-gutter-sm";
const rowClass = card + " flex w-full items-center justify-between gap-gutter-sm text-left";
const rowLabel = "font-label text-label-lg";
const subLabel = "font-body text-body-md " + muted;
const tabAccent = ["bg-orange-vibrant", "text-on-orange-vibrant"];
const entryUrl = (entry) => paths.payments + "/" + encodeURIComponent(entry.referenceId);

export function status(state) {
  return states[state] ?? "Status indisponível";
}
export function pendingHint(element) {
  if (element) element.innerHTML = '<div class="stitch-skeleton" role="status" aria-label="Carregando"></div>';
}
export function rowNotice(element, message) {
  if (element) element.innerHTML = `<p class="${subLabel}" role="status">${esc(message)}</p>`;
}
export async function fillSection(element, load, draw, signal) {
  if (!element) return;
  pendingHint(element);
  try {
    const data = await load();
    if (!signal?.aborted) draw(data);
  } catch (error) {
    if (!signal?.aborted) rowNotice(element, errorMessage(error));
  }
}

function isCredit(entry) {
  return ["DEPOSIT", "IN"].includes(entry.direction);
}
function isRefund(entry) {
  return entry.refundedAmount > 0 || entry.status === "REFUND_PENDING";
}
function methodName(method) {
  return methods[method] ?? "Movimentação";
}
function entryLabel(entry) {
  return entry.category === "TRANSFER" ? "Transferência interna"
    : entry.description || methodName(entry.method);
}
function entryType(entry) {
  return isRefund(entry) ? "refund" : isCredit(entry) ? "in" : "out";
}
function transactionButton(entry, template) {
  const type = entryType(entry);
  const glyph = type === "refund" ? "undo" : entry.method === "BOLETO" ? "barcode_scanner"
    : isCredit(entry) ? "south_west" : "north_east";
  const signed = (isCredit(entry) ? "+ " : "− ") + brl(entry.amount);
  const row = template?.cloneNode(true);
  if (row) {
    const symbol = query(row, ".material-symbols-outlined");
    const labels = symbol?.nextElementSibling ?? symbol?.parentElement.nextElementSibling;
    const description = labels?.children[0];
    const metadata = labels?.children[1];
    const last = row.lastElementChild;
    const value = query(row, "[data-real]") ?? (last?.tagName === "SPAN" ? last : last?.firstElementChild);
    if (symbol && description && metadata && value) {
      row.removeAttribute("data-ref");
      row.dataset.type = type;
      symbol.textContent = glyph;
      description.textContent = entryLabel(entry);
      metadata.textContent = dateTime(entry.createdAt)
        + (value.nextElementSibling ? "" : " • " + status(entry.status));
      amount(value, signed);
      if (value.nextElementSibling && value.nextElementSibling.tagName === "SPAN") {
        value.nextElementSibling.textContent = status(entry.status);
      }
      if (row.tagName !== "BUTTON") {
        row.tabIndex = 0;
        row.setAttribute("role", "button");
        row.onkeydown = (event) => {
          if (event.key === " " || event.key === "Enter") {
            event.preventDefault();
            row.click();
          }
        };
      }
      return row;
    }
  }
  const button = document.createElement("button");
  button.type = "button";
  button.className = rowClass;
  button.innerHTML = `<span class="flex items-center gap-gutter-sm min-w-0">
    ${icon(glyph)}<span class="flex flex-col min-w-0">
      <span class="${rowLabel}">${esc(entryLabel(entry))}</span>
      <span class="${subLabel}">${esc(dateTime(entry.createdAt))} • ${esc(status(entry.status))}</span>
    </span></span><span data-transaction-amount class="font-mono text-mono-md"></span>`;
  amount(query(button, "[data-transaction-amount]"), signed);
  return button;
}

export function drawEntries(container, entries, inspect, template) {
  if (!container) return;
  container.replaceChildren();
  if (!entries.length) {
    rowNotice(container, "Nenhuma movimentação encontrada.");
    return;
  }
  for (const entry of entries) {
    const button = transactionButton(entry, template);
    button.onclick = () => inspect(entry);
    container.append(button);
  }
}

function stripeUrl(value) {
  try {
    const url = new URL(value);
    if (url.protocol === "https:" && url.hostname === "checkout.stripe.com") return url.href;
  } catch {}
  return "";
}

function checkoutMarkup(payment) {
  const url = stripeUrl(payment?.actionUrl);
  return url ? `<a class="${primaryStyle}" href="${esc(url)}" target="_blank" rel="noopener noreferrer">Abrir checkout</a>` : "";
}

export function paymentStatus(payment, refreshView) {
  const panel = dialog("Pagamento", `<div class="flex flex-col gap-gutter-md">
    <div data-payment-body></div><form class="flex flex-col gap-gutter-sm">
    ${submitButton("Atualizar situação")}${feedback}</form></div>`);
  const body = query(panel, "[data-payment-body]");
  const form = query(panel, "form");
  let timer;
  const until = Date.now() + 30_000;
  function draw(current) {
    if (!panel.isConnected) return;
    clearTimeout(timer);
    const pending = ["PENDING", "PROCESSING"].includes(current.status);
    body.innerHTML = `<div class="flex flex-col gap-gutter-sm">
      <span class="font-label text-label-lg">${esc(methodName(current.method))} • ${esc(status(current.status))}</span>
      <span class="font-mono text-mono-md">${esc(brl(current.amount))}</span>
      ${pending ? '<div class="stitch-skeleton" aria-hidden="true"></div>' : ""}
      ${checkoutMarkup(current)}
    </div>`;
    if (pending && Date.now() < until) timer = setTimeout(() => form.requestSubmit(), 2800);
  }
  panel.addEventListener("close", () => { clearTimeout(timer); refreshView(); }, { once: true });
  bindForm(form, () => api(paths.payments + "/" + encodeURIComponent(payment.id)), draw);
  draw(payment);
}

function eligibleForRefund(entry) {
  return entry.category === "PAYMENT" && entry.status === "SUCCEEDED" &&
    !entry.refundedAmount && ![entry.method, entry.actualMethod].some((method) => /^(boleto)$/i.test(method));
}

function refund(entry, refreshView) {
  confirm("Solicitar estorno integral", "Solicitar estorno de " + brl(entry.amount) + "?",
    "Solicitar estorno", () => post(entryUrl(entry) + "/refund"),
    (payment) => paymentStatus(payment, refreshView));
}

export function inspectEntry(entry, refreshView, details) {
  const panel = details?.panel ?? dialog("Linha do tempo", '<div data-history></div>');
  const body = details?.body ?? query(panel, "[data-history]");
  const token = Symbol("history");
  body.historyToken = token;
  const live = () => body.isConnected && body.historyToken === token;
  const title = details?.reference;
  if (title) title.textContent = entry.referenceId;
  pendingHint(body);

  const menu = details?.menu;
  const refundButton = menu && query(menu, "button");
  if (refundButton) {
    refundButton.disabled = !eligibleForRefund(entry);
    refundButton.title = refundButton.disabled ? "Estorno indisponível para esta movimentação" : "";
    const description = query(refundButton, "div span:last-child");
    setText(description, refundButton.disabled ? "Indisponível" : "Estorno integral");
    refundButton.onclick = () => refund(entry, refreshView);
  }

  void (async () => {
    try {
      const history = await api(paths.statements + "/" + encodeURIComponent(entry.referenceId) + "/history");
      if (!live()) return;
      body.innerHTML = `<div class="flex flex-col gap-gutter-sm">
        ${history.map((event) => `<div class="${rowClass}"><span>${esc(status(event.status))}</span>
          <span class="${subLabel}">${esc(dateTime(event.occurredAt))}</span></div>`).join("")}
        ${!history.length ? '<p>Nenhuma transição registrada.</p>' : ""}
        ${!refundButton && eligibleForRefund(entry) ? `<button type="button" class="${secondaryStyle}" data-refund>Solicitar estorno integral</button>` : ""}
        ${entry.category === "PAYMENT" ? `<button type="button" class="${secondaryStyle}" data-payment-details>Consultar pagamento</button>` : ""}
      </div>`;
      const button = query(body, "[data-refund]");
      if (button) button.onclick = () => refund(entry, refreshView);
      const payment = query(body, "[data-payment-details]");
      if (payment) payment.onclick = async () => {
        payment.disabled = true;
        try {
          const result = await api(entryUrl(entry));
          if (live()) paymentStatus(result, refreshView);
        } catch (error) {
          if (live()) noticeMessage(errorMessage(error));
        } finally {
          payment.disabled = false;
        }
      };
    } catch (error) {
      if (live()) rowNotice(body, errorMessage(error));
    }
  })();
}

export function wireStatements(root, context) {
  const filters = all(root, "button[data-filter]");
  const firstRow = query(root, "#statement-list > [data-type], main section > [data-type]");
  const template = firstRow?.cloneNode(true);
  const list = firstRow?.parentElement;
  if (!list) return;
  const aside = query(root, "main aside");
  const header = aside?.firstElementChild;
  const details = aside && {
    panel: aside, body: header?.nextElementSibling, reference: query(aside, "#selected-ref"),
    menu: query(aside, "#timeline-menu"),
  };
  const menu = query(aside ?? root, "#timeline-menu-btn");
  if (menu && details?.menu) {
    menu.onclick = () => {
      details.menu.hidden = !details.menu.hidden;
      menu.setAttribute("aria-expanded", String(!details.menu.hidden));
    };
  }
  if (details?.body) {
    rowNotice(details.body, "Selecione uma movimentação.");
    setText(details.reference, "—");
    const button = query(details.menu, "button");
    if (button) button.disabled = true;
  }
  const controls = filters[0]?.parentElement;
  const metadata = controls?.nextElementSibling?.tagName === "SPAN" ? controls.nextElementSibling : null;
  const pager = document.createElement("div");
  pager.className = "flex items-center justify-between gap-gutter-sm mt-gutter-sm";
  pager.innerHTML = `<button type="button" class="${secondaryStyle}" data-prev>Anterior</button>
    <span class="${subLabel}" data-page role="status"></span>
    <button type="button" class="${secondaryStyle}" data-next>Próxima</button>`;
  list.after(pager);
  let filter = context.interaction === "estorno" ? "refund" : "all";
  const pageSize = 20;
  let page = 0;
  let result;
  let generation = 0;
  const previous = query(pager, "[data-prev]");
  const next = query(pager, "[data-next]");
  const label = query(pager, "[data-page]");
  const metrics = all(root, "main > section:first-of-type article");
  const inbound = metrics[1] ?? query(root, "main > section:first-of-type > span:last-child");
  const totals = (entries, credit) => entries
    .filter((entry) => isCredit(entry) === credit && ["SUCCEEDED", "REFUNDED", "PARTIALLY_REFUNDED"].includes(entry.status))
    .reduce((sum, entry) => sum + Math.max(0, entry.amount - (entry.refundedAmount || 0)), 0);
  if (metrics.length > 1) {
    setText(metrics[1].firstElementChild, "Entradas na página");
    setText(metrics[2]?.firstElementChild, "Saídas na página");
  }
  function draw() {
    for (const button of filters) {
      const active = button.dataset.filter === filter;
      button.setAttribute("aria-pressed", String(active));
      tabAccent.forEach((className) => button.classList.toggle(className, active));
    }
    if (!result) return;
    const visible = result.items.filter((entry) => filter === "all" || (filter === "refund"
      ? isRefund(entry) : isCredit(entry) === (filter === "in")));
    drawEntries(list, visible, (entry) => inspectEntry(entry, refresh, details), template);
    const text = "Página " + (result.page + 1) + " • " + visible.length + (visible.length === 1 ? " lançamento" : " lançamentos");
    setText(metadata, text);
    setText(label, text);
    previous.disabled = page === 0;
    next.disabled = (page + 1) * pageSize >= result.total;
    pager.hidden = result.total <= pageSize;

    if (inbound) amount(metrics.length > 1 ? inbound.lastElementChild : inbound, "+ " + brl(totals(result.items, true)));
    if (metrics[2]) amount(metrics[2].lastElementChild, "− " + brl(totals(result.items, false)));
  }
  function refresh() {
    const turn = ++generation;
    result = null;
    previous.disabled = next.disabled = true;
    if (details?.body) {
      details.body.historyToken = null;
      rowNotice(details.body, "Selecione uma movimentação.");
      setText(details.reference, "—");
      const button = query(details.menu, "button");
      if (button) button.disabled = true;
    }
    void fillSection(list, () => api(paths.statements + "?page=" + page + "&size=" + pageSize, { signal: context.signal }), (value) => {
      if (turn !== generation) return;
      result = value;
      draw();
    }, context.signal);
  }
  for (const button of filters) button.onclick = () => { filter = button.dataset.filter; draw(); };
  previous.onclick = () => { if (page > 0) { page--; refresh(); } };
  next.onclick = () => { page++; refresh(); };
  draw();
  refresh();
}

function methodOptions(available) {
  return Object.entries(methods)
    .filter(([key]) => key !== "INTERNAL_TRANSFER" && available[key] === true)
    .map(([key, label]) => `<option value="${key}">${esc(label)}</option>`).join("");
}

function operationForm(available, scheduled) {
  const options = methodOptions(available);
  if (!options) return '<p>Nenhum método disponível neste ambiente.</p>';
  return `<form class="flex flex-col gap-gutter-md">
    <label class="flex flex-col gap-gutter-xs font-label text-label-md">Método
      <select class="${fieldStyle}" name="method" required>${options}</select></label>
    ${field("Valor (BRL)", "amount", "text", 'inputmode="decimal" placeholder="0,00"')}
    <label class="flex flex-col gap-gutter-xs font-label text-label-md">Descrição
      <input class="${fieldStyle}" name="description" maxlength="140" ${scheduled ? "required" : ""}></label>
    ${scheduled ? field("Data e hora", "dueAt", "datetime-local") : ""}
    ${submitButton(scheduled ? "Confirmar agendamento" : "Confirmar depósito")}${feedback}</form>`;
}

export function startOperation(available, scheduled, refreshView) {
  const panel = dialog(scheduled ? "Agendar operação" : "Depositar", operationForm(available, scheduled));
  const form = query(panel, "form");
  if (!form) return;
  const keyFor = idempotencyKey();
  bindForm(form, (values) => {
    const data = {
      method: values.method, amount: amountInCents(values.amount),
      description: values.description.trim() || "Depósito SimuBank",
    };
    if (scheduled) {
      if (!values.description.trim()) throw new Error("Informe a descrição do agendamento.");
      const due = new Date(values.dueAt);
      if (!(due > new Date())) throw new Error("Escolha uma data e hora futuras.");
      data.dueAt = due.toISOString();
    } else {
      data.direction = "DEPOSIT";
    }
    return post(scheduled ? paths.schedules : paths.payments, { ...data, idempotencyKey: keyFor(data) });
  }, (result) => {
    panel.close();
    if (!scheduled) paymentStatus(result, refreshView);
    else {
      noticeMessage("Operação agendada.");
      refreshView();
    }
  });
}

export function hasMethods(available) {
  return !!methodOptions(available);
}

export function drawSchedules(container, items, refresh) {
  container.replaceChildren();
  if (!items.length) {
    rowNotice(container, "Nenhum agendamento encontrado.");
    return;
  }
  for (const entry of items) {
    const row = document.createElement("div");
    row.className = rowClass;
    row.innerHTML = `<span class="flex items-center gap-gutter-sm min-w-0">${icon("calendar_clock")}
      <span class="flex flex-col min-w-0"><span class="${rowLabel}">${esc(entry.description || methodName(entry.method))}</span>
      <span class="${subLabel}">${esc(dateTime(entry.dueAt))} • ${esc(status(entry.status))}</span></span>
      </span><span class="flex flex-col items-end gap-gutter-xs"><span data-scheduled-amount class="font-mono"> </span>
      ${entry.status === "SCHEDULED" ? `<button type="button" class="${secondaryStyle}" data-cancel>Cancelar</button>` : ""}</span>`;
    amount(query(row, "[data-scheduled-amount]"), brl(entry.amount));
    const button = query(row, "[data-cancel]");
    if (button) button.onclick = () => confirm("Cancelar agendamento",
      "Cancelar a operação agendada?", "Cancelar agendamento",
      () => api(paths.schedules + "/" + encodeURIComponent(entry.id), { method: "DELETE" }),
      () => { noticeMessage("Agendamento cancelado."); refresh(); });
    container.append(row);
  }
}
