import { amountInCents, api, recipientKey, idempotencyKey, errorMessage, paths, post } from "./api.js?v=5";
import {
  all, amount, bindCopy, bindRecipientFields, recipientFields, fieldStyle, muted, primaryStyle, bindBalance, bindForm, brl, buttonNamed, confirm, dateTime, dialog, esc, feedback,
  field, noticeMessage, query, secondaryStyle, setText, submitButton, unavailable,
} from "./ui.js?v=5";
import {
  drawEntries, drawSchedules, fillSection, hasMethods, inspectEntry, rowNotice,
  paymentStatus, startOperation, wireStatements,
} from "./transactions.js?v=5";

const inputForm = "flex flex-col gap-gutter-md";

function leafText(root, selector, pattern, replacement) {
  const elements = all(root, selector).filter((node) => !node.children.length && pattern.test(node.textContent.trim()));
  for (const node of elements) node.textContent = replacement;
}

function maskedCpf(value) {
  const digits = String(value ?? "").replace(/\D/g, "");
  return digits.length === 11 ? "•••." + digits.slice(3, 6) + "." + digits.slice(6, 9) + "-••" : "—";
}

function locationLabel(address) {
  return address?.postalCode
    ? String(address.postalCode).replace(/^(\d{5})(\d{3})$/, "$1-$2")
      + " • " + address.city + "/" + address.state : "—";
}

function cleanSamples(root, context) {
  const name = context.client?.fullName || "Titular";
  const shortName = name.split(/\s+/)[0];
  const initials = name.split(/\s+/).slice(0, 2).map((part) => part[0]).join("").toUpperCase();
  leafText(root, "span", /^Jorge$/, shortName);
  leafText(root, "span,p,h1", /^Jorge Oliveira$/, name);
  leafText(root, "span,p,h1", /^Olá, Jorge!?$/, "Olá, " + shortName);
  leafText(root, "span", /^JO$/, initials);
  leafText(root, "span,p", /^Ag 0001.*84920-3$|^Agência 0001.*84920-3$/, "Conta corrente BRL");
  leafText(root, "span,p", /^CPF •••\..*84920-3$/, "CPF " + maskedCpf(context.client?.cpf));
  leafText(root, "span,p", /^•••\.482\.910-••$/, maskedCpf(context.client?.cpf));
  leafText(root, "span,p", /^(CEP )?01310-100 • São Paulo\/SP$/, locationLabel(context.client?.address));
  for (const node of all(root, "p,span,[data-real]")) {
    if (!node.children.length && /R\$\s*\d/.test(node.textContent)) {
      if (node.hasAttribute("data-real")) node.dataset.real = "";
      node.textContent = "—";
    }
  }
  leafText(root, "span,p", /^•••• (8492|1234)$/, "—");
  for (const input of all(root, "input")) {
    input.removeAttribute("value");
    if (input.type !== "checkbox") input.value = "";
  }
  for (const badge of all(root, '[data-component-id="badge-numeric"],[data-component-id="badge-dot"]')) {
    const count = context.sessions.length;
    badge.hidden = count < 2;
    badge.setAttribute("aria-label", count + " sessões ativas");
    if (badge.dataset.componentId === "badge-numeric") setText(query(badge, "span"), String(count));
  }
}

function showAmounts(root, account, page) {
  const available = query(root, '[id^="available-balance-"]');
  amount(available, brl(account?.available));
  amount(query(root, '[id^="total-balance-"]'), brl(account?.balance));
  amount(query(root, '[id^="reserved-balance-"]'), brl(account?.reserved));
  if (page === "extrato") {
    const summary = query(root, "main > section:first-of-type");
    const balance = summary && (query(summary, "article:first-child p") ?? query(summary, "div > span:last-child"));
    amount(balance, brl(account?.available));
  }
}

function accountPanel(panel, account) {
  if (!account?.phone) {
    rowNotice(panel, "A conta ainda não está disponível.");
    return;
  }
  panel.innerHTML = '<h2 class="font-headline text-title-lg">Minhas chaves</h2>';
  const phone = account.phone.replace(/^(..)(.....)(....)$/, "($1) $2-$3");
  for (const [label, action, display, value] of [
    ["Telefone", "Copiar telefone", phone, account.phone],
    ["Chave aleatória", "Copiar chave aleatória", account.randomKey, account.randomKey],
  ]) {
    if (!value) continue;
    const row = document.createElement("div");
    row.className = "flex flex-col gap-gutter-xs";
    row.innerHTML = `<label class="flex flex-col gap-gutter-xs font-label text-label-md">${label}
      <input readonly data-copy-value class="${fieldStyle} font-mono" value="${esc(display)}">
    </label>
    <div class="flex items-center gap-gutter-sm">
      <button type="button" class="${secondaryStyle}" data-copy>${action}</button>
      <span data-copy-status role="status"></span>
    </div>`;
    bindCopy(row, value);
    panel.append(row);
  }
}

const modes = {
  send: ["Enviar Pix", "O pagamento é feito na Stripe de teste. O destinatário recebe o crédito sem precisar criar uma cobrança.", "Gerar Pix"],
  receive: ["Cobrar", "Compartilhe o QR Code ou o Pix Copia e Cola para receber na sua conta.", "Gerar cobrança"],
  transfer: ["Transferir saldo", "O valor sai do seu saldo virtual e entra na outra conta SimuBank.", "Revisar transferência"],
};

function wirePix(root, context) {
  const section = query(root, "main section");
  accountPanel(query(root, "main aside"), context.account);
  if (!context.account?.id) {
    rowNotice(section, "Aguarde a abertura da conta para movimentar valores.");
    return;
  }
  section.innerHTML = `<div class="bank-heading">
    <h2 class="font-headline text-title-lg">Pix e transferências</h2><span data-available></span></div>
    <div class="bank-actions" role="group" aria-label="Operação"></div>
    <div data-operation></div>`;
  function showAvailable(account) {
    amount(query(section, "[data-available]"), "Disponível: " + brl(account.available));
  }
  showAvailable(context.account);
  async function refreshBalance() {
    try {
      const updated = await api(paths.account, { signal: context.signal });
      if (!context.signal.aborted) {
        context.account = updated;
        showAvailable(updated);
      }
    } catch (error) {
      if (!context.signal.aborted) noticeMessage(errorMessage(error));
    }
  }
  const actions = query(section, ".bank-actions");
  const content = query(section, "[data-operation]");
  let keyFor = idempotencyKey();
  const initial = context.interaction === "transferir" ? "transfer"
    : context.interaction === "pix-qr" ? "receive" : "send";
  let pixEnabled;
  let mode = initial;
  function select(next) {
    if (query(content, '[aria-busy="true"]')) return;
    mode = next;
    if (section.isConnected) {
      history.replaceState(null, "", "#" + ({ transfer: "transferir", receive: "pix-qr", send: "pix" })[mode]);
    }
    for (const button of actions.children) {
      const active = button.dataset.mode === mode;
      button.className = active ? primaryStyle : secondaryStyle;
      button.setAttribute("aria-pressed", String(active));
    }
    const internal = mode === "transfer";
    if (!internal && !pixEnabled) {
      rowNotice(content, pixEnabled === undefined ? "Consultando disponibilidade do Pix…"
        : "Pix indisponível. Você ainda pode transferir saldo entre contas.");
      return;
    }
    const [, hint, label] = modes[mode];
    content.innerHTML = `<form class="${inputForm}">
      <p class="${muted}">${hint}</p>
      ${mode === "receive" ? "" : recipientFields()}
      ${field("Valor (BRL)", "amount", "text", 'inputmode="decimal" placeholder="0,00"')}
      ${internal ? "" : `<label class="flex flex-col gap-gutter-xs">Descrição (opcional)
        <input class="${fieldStyle}" name="description" maxlength="140"></label>`}
      <div class="bank-actions">${submitButton(label)}
        <button type="reset" class="${secondaryStyle}">Limpar</button></div>${feedback}
    </form>`;
    const form = query(content, "form");
    if (mode !== "receive") {
      bindRecipientFields(form);
    } else {
      form.onreset = () => setText(query(form, "[data-feedback]"), "");
    }
    bindForm(form, (values) => {
      const data = { amount: amountInCents(values.amount) };
      if (mode !== "receive") {
        data.recipient = recipientKey(values, context.account);
      }
      if (internal) {
        if (data.amount > context.account.available) throw Error("Saldo disponível insuficiente.");
        return data;
      }
      if (values.description.trim()) data.description = values.description.trim();
      return post(paths.pix, { ...data, idempotencyKey: keyFor(data) });
    }, (result) => {
      if (!internal) {
        keyFor = idempotencyKey();
        form.reset();
        paymentStatus(result, refreshBalance, true);
        return;
      }
      confirm("Confirmar transferência",
        "Transferir " + brl(result.amount) + " do seu saldo para " + result.recipient.value + "?",
        "Transferir", () => post(paths.transfers, { ...result, reference: keyFor(result) }),
        () => {
          keyFor = idempotencyKey();
          form.reset();
          queueMicrotask(() => setText(query(form, "[data-feedback]"), "Transferência concluída."));
          void refreshBalance();
        });
    });
  }
  for (const [key, [label]] of Object.entries(modes)) {
    const button = document.createElement("button");
    button.type = "button";
    button.dataset.mode = key;
    button.textContent = label;
    button.onclick = () => { if (mode !== key) select(key); };
    actions.append(button);
  }
  select(mode);
  void api(paths.methods, { signal: context.signal }).then((methods) => {
    pixEnabled = methods.PIX === true;
  }).catch(() => {
    pixEnabled = false;
  }).finally(() => {
    if (!context.signal.aborted && mode !== "transfer") select(mode);
  });
}

function wireBills(root, context) {
  const section = query(root, "main section");
  section.innerHTML = `<h2 class="font-headline text-title-lg">Boleto de depósito</h2>
    <p>Gere um boleto de teste para adicionar saldo. O SimuBank não paga boletos por linha digitável.</p>
    <div data-issue></div>`;
  const issue = query(section, "[data-issue]");
  void fillSection(issue, () => api(paths.methods, { signal: context.signal }), (methods) => {
    if (!context.account || !methods.BOLETO) {
      rowNotice(issue, "A emissão está desativada neste ambiente.");
      return;
    }
    issue.innerHTML = `<button type="button" class="${primaryStyle}">Gerar boleto</button>`;
    query(issue, "button").onclick = () => startOperation({ BOLETO: true }, false, context.refresh);
  }, context.signal);
  const aside = query(root, "main aside");
  aside.innerHTML = '<h2 class="font-headline text-title-lg">Boletos recentes</h2><div class="flex flex-col gap-gutter-sm"></div>';
  const history = query(aside, "div");
  void fillSection(history, () => api(paths.statements + "?size=20", { signal: context.signal }), (data) => {
    const bills = data.items.filter((entry) => [entry.method, entry.actualMethod].some((method) => /^boleto$/i.test(method)));
    drawEntries(history, bills, (entry) => inspectEntry(entry, context.refresh));
  }, context.signal);
}

function asButton(link) {
  const button = document.createElement("button");
  button.type = "button";
  button.className = link.className;
  button.innerHTML = link.innerHTML;
  link.replaceWith(button);
  return button;
}

function wireDashboard(root, context) {
  const recent = query(root, '[id^="panel-extrato-"]');
  const planned = query(root, '[id^="panel-agendamentos-"]');
  const tabRecent = query(root, '[id^="tab-extrato-"]');
  const tabPlanned = query(root, '[id^="tab-agendamentos-"]');
  const activeClass = tabRecent.className;
  const inactiveClass = tabPlanned.className;
  let scheduled = context.interaction === "agendar";
  function selectTabs() {
    tabRecent.className = scheduled ? inactiveClass : activeClass;
    tabPlanned.className = scheduled ? activeClass : inactiveClass;
    tabRecent.setAttribute("aria-selected", String(!scheduled));
    tabRecent.tabIndex = scheduled ? -1 : 0;
    tabPlanned.setAttribute("aria-selected", String(scheduled));
    tabPlanned.tabIndex = scheduled ? 0 : -1;
    recent.hidden = scheduled;
    planned.hidden = !scheduled;
  }
  tabRecent.onclick = () => { scheduled = false; selectTabs(); };
  tabPlanned.onclick = () => { scheduled = true; selectTabs(); };
  for (const tab of [tabRecent, tabPlanned]) tab.onkeydown = (event) => {
    if (!["ArrowLeft", "ArrowRight"].includes(event.key)) return;
    event.preventDefault();
    const next = tab === tabRecent ? tabPlanned : tabRecent;
    next.click();
    next.focus();
  };
  selectTabs();

  const recentTemplate = recent.firstElementChild?.cloneNode(true);
  const refreshRecent = () => fillSection(recent, () => api(paths.statements + "?size=5", { signal: context.signal }),
    (result) => drawEntries(recent, result.items, (entry) => inspectEntry(entry, context.refresh), recentTemplate), context.signal);
  const refreshSchedules = () => fillSection(planned, () => api(paths.schedules + "?size=20", { signal: context.signal }),
    (items) => {
      setText(query(tabPlanned, "span") ?? tabPlanned, "Agendamentos (" + items.length + ")");
      drawSchedules(planned, items, refreshSchedules, context.refresh);
    }, context.signal);
  void refreshRecent();
  void refreshSchedules();

  const account = query(root, "[data-account-panel]");
  accountPanel(account, context.account);
  account.insertAdjacentHTML("beforeend", `<div class="bank-actions">
    ${query(root, 'a[href="#depositar"]') ? "" : '<a href="#depositar" class="' + secondaryStyle + '">Depositar</a>'}
    <button type="button" data-purchase class="${secondaryStyle}">Simular compra</button></div>`);
  const scheduledLinks = all(root, 'a[href="#agendar"]').map(asButton);
  const depositLinks = all(root, 'a[href="#depositar"]').map(asButton);
  const purchase = query(account, "[data-purchase]");
  const operationButtons = [...depositLinks, purchase];
  const afterSchedule = () => {
    tabPlanned.click();
    void refreshSchedules();
  };
  for (const button of scheduledLinks) {
    button.disabled = !context.account;
    button.onclick = () => startOperation({}, true, afterSchedule, context.account);
  }
  for (const button of operationButtons) button.disabled = true;
  void api(paths.methods, { signal: context.signal }).then((available) => {
    if (context.signal.aborted) return;
    for (const button of scheduledLinks) {
      button.onclick = () => startOperation(available, true, afterSchedule, context.account);
    }
    for (const button of operationButtons) {
      if (!context.account || !hasMethods(available)) {
        unavailable(button, "Nenhum método de pagamento disponível");
      } else {
        button.disabled = false;
        button.onclick = () => startOperation(available, false, context.refresh, null, button === purchase);
      }
    }
  }).catch(() => {
    if (!context.signal.aborted) for (const button of operationButtons) unavailable(button, "Métodos indisponíveis");
  });

  const support = query(root, 'a[href="#apoiar"]');
  if (support) {
    unavailable(support, "Link de apoio indisponível");
    void api(paths.support, { signal: context.signal }).then((data) => {
      if (context.signal.aborted || !data?.paymentLink) return;
      const url = new URL(data.paymentLink);
      if (url.protocol !== "https:" || url.hostname !== "buy.stripe.com") return;
      support.removeAttribute("aria-disabled");
      support.removeAttribute("title");
      support.href = url.href;
      support.target = "_blank";
      support.rel = "noopener noreferrer";
    }).catch(() => {});
  }

  const security = all(root, "aside article").find((element) => query(element, "h3")?.textContent.trim() === "Sessões e Segurança");
  if (security) {
    setText(query(security, "header > span"), context.sessions.length + (context.sessions.length === 1 ? " ativa" : " ativas"));
    const examples = all(security, ":scope > div");
    examples.forEach((item) => item.remove());
    const status = document.createElement("p");
    status.className = "font-body text-body-md";
    status.textContent = "Sessões verificadas pelo SimuBank.";
    security.append(status);
  }
}

function addressInputs(address = {}) {
  return field("CEP", "postalCode", "text", 'maxlength="9" inputmode="numeric" value="' + esc(address.postalCode) + '"')
    + field("Logradouro", "street", "text", 'value="' + esc(address.street) + '"')
    + field("Número", "number", "text", 'value="' + esc(address.number) + '"')
    + field("Bairro", "neighborhood", "text", 'value="' + esc(address.neighborhood) + '"')
    + field("Cidade", "city", "text", 'value="' + esc(address.city) + '"')
    + field("UF", "state", "text", 'maxlength="2" value="' + esc(address.state) + '"')
    + `<label class="flex flex-col gap-gutter-xs">Complemento
        <input name="complement" class="${secondaryStyle}" maxlength="100" value="${esc(address.complement)}"></label>`;
}

function identityInputs(client) {
  const name = field("Nome completo", "fullName", "text", 'maxlength="160" value="' + esc(client.fullName) + '"');
  const birth = field("Data de nascimento", "birthDate", "date", 'value="' + esc(client.birthDate) + '"');
  return name + birth;
}

function clientData(values) {
  const { fullName, birthDate, postalCode, street, number, complement, neighborhood, city, state } = values;
  return {
    fullName: fullName.trim(), birthDate,
    address: {
      postalCode: postalCode.trim(), street: street.trim(), number: number.trim(),
      complement: complement.trim(), neighborhood: neighborhood.trim(), city: city.trim(),
      state: state.trim().toUpperCase(),
    },
  };
}

function editClient(context) {
  const { client } = context;
  const edit = dialog("Alterar dados", `<form class="${inputForm}">${identityInputs(client)}
    ${addressInputs(client.address)}${submitButton("Solicitar código")}${feedback}</form>`);
  bindForm(query(edit, "form"), (values) => post(paths.client + "/changes", clientData(values)), ({ requestId }) => {
    const verification = dialog("Confirmar alteração", `<form class="${inputForm}">
      <p>Informe o código enviado ao seu e-mail verificado.</p>
      ${field("Código", "code", "text", 'autocomplete="one-time-code" inputmode="numeric" maxlength="8" pattern="[0-9]{8}"')}
      ${submitButton("Confirmar alteração")}${feedback}</form>`);
    bindForm(query(verification, "form"), (values) =>
      post(paths.client + "/changes/" + encodeURIComponent(requestId) + "/confirm", values), () => {
      verification.close();
      noticeMessage("Dados atualizados.");
      context.refresh();
    });
  });
}

function sessionsView(root, sessions, context) {
  const section = all(root, "main section").find((node) => query(node, "h2")?.textContent === "Sessões ativas");
  if (!section) return;
  const header = section.firstElementChild;
  const summary = query(header, ":scope > span");
  setText(summary, sessions.length + " ativas");
  leafText(header, "p", /^Limite máximo de \d+ dispositivos simultâneos$/, "Dispositivos com acesso à conta");
  const desktop = header.tagName === "HEADER";
  const existing = desktop ? header.nextElementSibling : section;
  const rowTemplate = desktop ? existing.firstElementChild : header.nextElementSibling;
  const rowClass = rowTemplate?.className ?? "flex items-center justify-between gap-gutter-sm";
  if (desktop) existing.replaceChildren();
  else for (const row of all(section, ":scope > div").slice(1)) row.remove();
  for (const session of sessions) {
    const row = document.createElement("div");
    row.className = rowClass;
    row.innerHTML = `<div class="flex items-center gap-gutter-sm">${desktop ? '<span class="material-symbols-outlined" aria-hidden="true">devices</span>' : ""}
      <div class="flex flex-col"><span class="font-label text-label-lg">Sessão #${esc(session.sessionNumber)}</span>
      <span class="font-body text-body-md">Expira ${esc(dateTime(session.expiresAt))}</span></div></div>
      <button type="button" class="${secondaryStyle}">${session.current ? "Sair" : "Revogar"}</button>`;
    query(row, "button").onclick = session.current ? context.signOut : () => confirm("Revogar sessão",
      "O dispositivo precisará entrar novamente.", "Revogar",
      () => api(paths.sessions + "/" + encodeURIComponent(session.sessionId), { method: "DELETE" }),
      context.refresh);
    existing.append(row);
  }
}

function wireAccount(root, context) {
  const edit = buttonNamed(root, "Alterar dados") ?? buttonNamed(root, "Solicitar alteração cadastral");
  if (edit && context.client) edit.onclick = () => editClient(context);
  unavailable(query(root, '[id^="delete-account-"]'), "A API exige um identificador de usuário que a sessão não informa");
  sessionsView(root, context.sessions, context);
}

async function lookupPostalCode(input, button, fill) {
  const raw = input.value.replace(/\D/g, "");
  if (raw.length !== 8) {
    noticeMessage("Informe um CEP de oito dígitos.");
    input.focus();
    return;
  }
  button.disabled = true;
  const spin = setTimeout(() => noticeMessage("Buscando endereço…"), 150);
  try {
    const response = await fetch("https://viacep.com.br/ws/" + raw + "/json/", {
      credentials: "omit", referrerPolicy: "no-referrer", signal: AbortSignal.timeout(8000),
    });
    if (!response.ok) throw Error("Consulta de CEP indisponível.");
    const address = await response.json();
    if (address.erro) throw Error("CEP não encontrado.");
    if (!input.isConnected || input.value.replace(/\D/g, "") !== raw) return;
    fill(address);
    noticeMessage("Endereço atualizado.");
  } catch (error) {
    if (input.isConnected) noticeMessage(errorMessage(error));
  } finally {
    clearTimeout(spin);
    button.disabled = false;
  }
}

function wireOnboarding(root, context) {
  const mobile = !!query(root, "#cep-input-m");
  const variant = mobile ? "m" : "d";
  const cep = query(root, "#cep-input-" + variant);
  const search = query(root, "#btn-buscar-cep-" + variant);
  const street = query(root, "#logradouro-" + variant);
  const number = query(root, "#numero-" + variant);
  const neighborhood = query(root, "#bairro-" + variant);
  const city = query(root, "#cidade-" + variant);
  const state = query(root, "#uf-" + variant);
  let postalDetails;
  search.onclick = () => lookupPostalCode(cep, search, (address) => {
    postalDetails = address;
    street.value = address.logradouro || "";
    if (neighborhood) neighborhood.value = address.bairro || "";
    city.value = mobile ? [address.bairro, [address.localidade, address.uf].filter(Boolean).join("/")].filter(Boolean).join(" • ")
      : address.localidade || "";
    if (state) state.value = address.uf || "";
    number.focus();
  });
  const back = query(root, 'a[href="#etapa-1"]');
  if (back) {
    const button = asButton(back);
    button.textContent = "Sair";
    button.onclick = context.signOut;
  }
  const create = query(root, 'a[href="#etapa-3"]');
  if (!create) return;
  asButton(create).onclick = () => {
    const dialogAddress = {
      postalCode: cep.value, street: street.value, number: number.value,
      neighborhood: neighborhood?.value || postalDetails?.bairro || "",
      city: mobile ? postalDetails?.localidade || "" : city.value,
      state: state?.value || postalDetails?.uf || "",
    };
    const panel = dialog("Criar conta bancária", `<form class="${inputForm}">
      ${identityInputs({fullName: context.enrollment?.name})}
      ${field("CPF", "cpf", "text", 'inputmode="numeric" maxlength="14" value="' + esc(context.enrollment?.cpf) + '"')}
      ${addressInputs(dialogAddress)}${submitButton("Criar conta")}${feedback}</form>`);
    bindForm(query(panel, "form"), (values) => post("/api/clients", {
      ...clientData(values), cpf: values.cpf.trim(),
    }), () => {
      panel.close();
      noticeMessage("Cadastro bancário criado.");
      context.refresh();
    });
  };
}

export function wireScreen(root, page, context) {
  cleanSamples(root, context);
  showAmounts(root, context.account, page);
  bindBalance(root);
  for (const button of all(root, "button").filter((item) => item.textContent.trim() === "Transferir agora")) {
    button.onclick = () => { location.hash = "transferir"; };
  }
  if (page === "inicio") wireDashboard(root, context);
  if (page === "pix") wirePix(root, context);
  if (page === "boletos") wireBills(root, context);
  if (page === "extrato") wireStatements(root, context);
  if (page === "conta") wireAccount(root, context);
  if (page === "endereco") wireOnboarding(root, context);
}
