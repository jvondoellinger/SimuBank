import { login, publicPost } from "./api.js?v=5";
import { all, bindForm, dialog, esc, feedback, field, query, setText, submitButton } from "./ui.js?v=5";

const policies = {
  privacidade: ["Política de Privacidade (LGPD — Lei nº 13.709/2018)",
    "O SimuBank coleta apenas os dados necessários para abertura de conta, prevenção a fraudes, autenticação e execução de transações (Pix, boletos e transferências). Você pode solicitar confirmação, correção, portabilidade ou exclusão dos seus dados a qualquer momento na área Conta e Sessões."],
  cookies: ["Política de Cookies e Sessões JWE",
    "Utilizamos cookies estritamente necessários (HttpOnly, SameSite) para manter sua sessão autenticada via JWE com renovação segura e lembrar sua preferência de tema claro ou escuro. Não utilizamos cookies de rastreamento publicitário de terceiros."],
  termos: ["Termos de Uso e Encerramento de Conta",
    "Ao criar sua conta no SimuBank, você concorda com as regras de uso do simulador financeiro. Caso solicite a exclusão da conta, o encerramento ocorre de imediato e você dispõe de um prazo de 30 dias para recuperá-la antes da eliminação definitiva dos dados, ressalvadas as obrigações legais de guarda fiscal no Brasil."],
};
const formClass = "flex flex-col gap-gutter-md";
const codeOptions = 'autocomplete="one-time-code" inputmode="numeric" maxlength="8" pattern="[0-9]{8}"';
const passwordOptions = 'autocomplete="new-password" minlength="15" maxlength="128"';
const emailOptions = 'autocomplete="email" maxlength="254"';

function feedbackNode(form) {
  if (!query(form, "[data-feedback]")) form.insertAdjacentHTML("beforeend", feedback);
  return query(form, "[data-feedback]");
}

function recoverPassword(email) {
  const panel = dialog("Recuperar senha", `<form class="${formClass}">
    ${field("E-mail", "email", "email", emailOptions)}
    ${submitButton("Enviar código")}${feedback}</form>`);
  const form = query(panel, "form");
  form.elements.email.value = email;
  bindForm(form, ({ email: address }) => publicPost("/api/users/password-recovery", { email: address.trim() }),
    (_, submitted) => {
      const address = submitted.elements.email.value.trim();
      const next = dialog("Confirmar recuperação", `<form class="${formClass}">
        <p>Se o e-mail estiver cadastrado, o código será enviado para ele.</p>
        ${field("Código", "code", "text", codeOptions)}${field("Nova senha", "newPassword", "password", passwordOptions)}
        ${submitButton("Salvar nova senha")}${feedback}</form>`);
      bindForm(query(next, "form"), ({ code, newPassword }) =>
        publicPost("/api/users/password-recovery/confirm", { email: address, code, newPassword }),
      (_, savedForm) => {
        for (const input of all(savedForm, "input,button")) input.disabled = true;
        setText(feedbackNode(savedForm), "Senha atualizada. Entre com a nova senha.");
      });
    });
}

function confirmEmail(email, complete) {
  const panel = dialog("Confirmar e-mail", `<form class="${formClass}">
    ${field("E-mail", "email", "email", emailOptions)}
    ${field("Código de confirmação", "code", "text", codeOptions)}
    ${submitButton("Confirmar e-mail")}${feedback}</form>`);
  const form = query(panel, "form");
  form.elements.email.value = email;
  bindForm(form, ({ email: address, code }) =>
    publicPost("/api/users/email-verifications/confirm", { email: address.trim(), code }), () => {
    panel.close();
    complete(form.elements.email.value.trim());
  });
}

function requestAccessCode(email, restore, complete) {
  const path = restore ? "/api/users/deletion/cancellation" : "/api/users/email-verifications";
  const title = restore ? "Cancelar exclusão agendada" : "Reenviar confirmação";
  const panel = dialog(title, `<form class="${formClass}">
    ${field("E-mail", "email", "email", emailOptions)}
    ${submitButton("Enviar código")}${feedback}</form>`);
  const form = query(panel, "form");
  form.elements.email.value = email;
  bindForm(form, async (values) => {
    const address = values.email.trim();
    await publicPost(path, { email: address });
    return address;
  }, (address) => {
    panel.close();
    if (!restore) {
      confirmEmail(address, complete);
      return;
    }
    const next = dialog("Confirmar recuperação da conta", `<form class="${formClass}">
      <p>Se houver uma exclusão agendada para esse e-mail, você receberá um código de recuperação.</p>
      ${field("Código de recuperação", "code", "text", codeOptions)}
      ${submitButton("Cancelar exclusão")}${feedback}</form>`);
    bindForm(query(next, "form"), ({ code }) => publicPost(path + "/confirm", { email: address, code }), () => {
      next.close();
      complete(address);
    });
  });
}

function wireLogin(root, context) {
  const form = query(root, 'form[id^="login-form-"]');
  const email = query(form, '[id^="login-id-"]');
  const password = query(form, '[id^="login-pass-"]');
  email.value = context.email;
  password.value = "";
  setText(feedbackNode(form), context.message);
  const toggle = query(form, '[id^="toggle-pass-"]');
  toggle.setAttribute("aria-pressed", "false");
  toggle.onclick = () => {
    const hidden = password.type === "password";
    password.type = hidden ? "text" : "password";
    toggle.setAttribute("aria-pressed", String(hidden));
    toggle.setAttribute("aria-label", hidden ? "Ocultar senha" : "Mostrar senha");
    setText(query(toggle, ".material-symbols-outlined"), hidden ? "visibility_off" : "visibility");
  };
  const forgot = query(form, '[id^="btn-forgot-"]');
  forgot.onclick = () => recoverPassword(email.value);
  query(form, "[data-verify]").onclick = () => requestAccessCode(email.value, false, context.onVerified);
  query(form, "[data-restore]").onclick = () => requestAccessCode(email.value, true, (address) => {
    email.value = address;
    setText(feedbackNode(form), "Exclusão cancelada. Entre com sua senha.");
    password.focus();
  });
  bindForm(form, (values) => login(values.email.trim(), values.password), () => context.onLogin(email.value.trim()));
}

function wireRegistration(root, context) {
  const source = query(root, '[id^="panel-step-1-"]');
  const form = document.createElement("form");
  for (const attr of source.attributes) form.setAttribute(attr.name, attr.value);
  form.replaceChildren(...source.childNodes);
  source.replaceWith(form);

  const fullName = query(form, '[id^="input-name-"]');
  const cpf = query(form, '[id^="input-cpf-"]');
  const email = query(form, '[id^="input-email-"]');
  const password = query(form, '[id^="input-pass-"]');
  for (const [input, name, autocomplete, maxLength] of [
    [fullName, "displayName", "name", 100], [cpf, "cpf", "off", 14],
    [email, "email", "email", 254], [password, "password", "new-password", 128],
  ]) {
    input.name = name;
    input.autocomplete = autocomplete;
    input.maxLength = maxLength;
    input.required = true;
    input.value = name === "email" ? context.email : "";
  }
  cpf.inputMode = "numeric";
  cpf.pattern = "[0-9]{11}|[0-9]{3}\\.[0-9]{3}\\.[0-9]{3}-[0-9]{2}";
  password.minLength = 15;
  for (const checkbox of all(form, 'input[type="checkbox"]')) {
    checkbox.checked = false;
    checkbox.required = true;
  }
  for (const control of all(root, "[data-open-policy],[data-open-policy-m]")) {
    const policy = policies[control.dataset.openPolicy ?? control.dataset.openPolicyM];
    if (policy) control.onclick = () => dialog(policy[0], `<p>${esc(policy[1])}</p>`);
  }

  const action = query(form, '[id^="btn-next-1-"]');
  action.type = "submit";
  form.insertAdjacentHTML("beforeend", `<div class="flex flex-col gap-gutter-sm">
    ${feedback}
    <a class="font-label text-label-lg text-light-primary dark:text-orange-vibrant hover:underline" href="#login">Já tenho conta</a>
    </div>`);
  const next = document.createElement("button");
  next.type = "button";
  next.className = "font-label text-label-lg text-light-primary dark:text-orange-vibrant hover:underline";
  next.textContent = "Já recebi o código";
  next.onclick = () => confirmEmail(email.value.trim(), (address) => context.onVerified(address));
  form.lastElementChild.append(next);
  bindForm(form, async ({ displayName, email: address, password: secret }) => {
    if (!displayName.trim()) throw new Error("Informe seu nome completo.");
    return publicPost("/api/users/register", { displayName: displayName.trim(), email: address.trim(), password: secret });
  }, (result) => {
    context.rememberRegistration({ name: fullName.value.trim(), cpf: cpf.value.trim(), email: email.value.trim() });
    password.value = "";
    action.disabled = true;
    setText(feedbackNode(form), result.verificationRequested
      ? "Cadastro recebido. Confirme seu e-mail antes de entrar."
      : "Cadastro recebido. Confirme seu e-mail para entrar.");
    confirmEmail(email.value.trim(), (address) => context.onVerified(address));
  });
}

export function wirePublicScreen(root, page, context) {
  for (const link of all(root, 'a[href="#inicio"]')) {
    if (page === "cadastro") link.href = "#login";
  }
  if (page === "login") wireLogin(root, context);
  if (page === "cadastro") wireRegistration(root, context);
}
