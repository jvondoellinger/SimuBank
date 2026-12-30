export const paths = {
  sessions: "/api/authentication/sessions",
  login: "/api/authentication/login",
  refresh: "/api/authentication/refresh",
  logout: "/api/authentication/logout",
  client: "/api/clients/me",
  account: "/api/accounts/me",
  statements: "/api/statements",
  schedules: "/api/accounts/me/scheduled-payments",
  payments: "/api/payments",
  pix: "/api/payments/pix",
  transfers: "/api/accounts/me/transfers",
  methods: "/api/payments/methods",
  support: "/api/support/developer",
};

export class ApiError extends Error {
  constructor(status, code) {
    super(code || "REQUEST_FAILED");
    this.status = status;
    this.code = this.message;
  }
}

let refreshInFlight;
let renewTimer;
let sessionGeneration = 0;

async function request(path, { method = "GET", body, signal } = {}) {
  const timeout = AbortSignal.timeout(26_000);
  const response = await fetch(path, {
    method,
    headers: body === undefined ? undefined : { "Content-Type": "application/json" },
    body: body === undefined ? undefined : JSON.stringify(body),
    credentials: "same-origin",
    cache: "no-store",
    signal: signal ? AbortSignal.any([signal, timeout]) : timeout,
  });
  const data = await response.text();
  let result;
  if (data && response.headers.get("Content-Type")?.includes("json")) result = JSON.parse(data);
  if (!response.ok) throw new ApiError(response.status, result?.code);
  return result;
}

function resetRenewal() {
  clearTimeout(renewTimer);
  sessionGeneration++;
}

function planRenewal(timing, generation) {
  if (generation !== sessionGeneration) return;
  clearTimeout(renewTimer);
  const delay = Date.parse(timing?.renewAt) - Date.now();
  if (Number.isFinite(delay)) {
    renewTimer = setTimeout(() => {
      void refresh().catch((error) => {
        if (error.status === 401 && generation === sessionGeneration) {
          window.dispatchEvent(new Event("simubank-session-lost"));
        }
      });
    }, Math.max(delay + 1000, 1000));
  }
}

function refresh() {
  if (refreshInFlight) return refreshInFlight;
  const generation = sessionGeneration;
  const renew = async () => {
    try {
      planRenewal(await request(paths.refresh, { method: "POST" }), generation);
    } catch (error) {
      if (error.code !== "RENEWAL_NOT_DUE") throw error;
    }
  };
  const task = navigator.locks ? navigator.locks.request("simubank-session", renew) : renew();
  refreshInFlight = task.finally(() => { refreshInFlight = undefined; });
  return refreshInFlight;
}

export async function api(path, options = {}) {
  try {
    return await request(path, options);
  } catch (error) {
    if (error.status !== 401 || options.signal?.aborted) throw error;
    try {
      await refresh();
      return await request(path, options);
    } catch (failure) {
      if (failure.status === 401 && !options.signal?.aborted) {
        resetRenewal();
        window.dispatchEvent(new Event("simubank-session-lost"));
      }
      throw failure;
    }
  }
}

export function post(path, body) {
  return api(path, { method: "POST", body });
}

export async function currentSessions(options) {
  return validateSessions(await api(paths.sessions, options));
}

function validateSessions(sessions) {
  if (!Array.isArray(sessions) || !sessions.some((session) => session?.current === true)) {
    throw new ApiError(503, "API_UNAVAILABLE");
  }
  return sessions;
}

export async function login(email, password) {
  resetRenewal();
  const generation = sessionGeneration;
  const timing = await request(paths.login, { method: "POST", body: { email, password } });
  // Access must be confirmed by the server, including that the browser accepted its cookies.
  const sessions = validateSessions(await request(paths.sessions));
  planRenewal(timing, generation);
  return sessions;
}

export async function logout() {
  resetRenewal();
  if (refreshInFlight) await refreshInFlight.catch(() => {});
  await request(paths.logout, { method: "POST" });
}

export function amountInCents(value) {
  const normalized = value.trim().replace(/^R\$\s*/, "");
  if (!/^(?:\d+|\d{1,3}(?:\.\d{3})+)(?:,\d{1,2})?$/.test(normalized)) {
    throw new Error("Informe um valor em reais, como 125,50.");
  }
  const [integer, fraction = ""] = normalized.replaceAll(".", "").split(",");
  const amount = Number(integer + fraction.padEnd(2, "0"));
  if (!Number.isSafeInteger(amount) || amount <= 0) throw new Error("Informe um valor válido.");
  return amount;
}

const messages = {
  INVALID_SCHEDULE_DATE: "Escolha uma data futura dentro do prazo permitido.",
  BANK_ACCOUNT_NOT_FOUND: "Conta não encontrada. Confira os dados do destinatário.",
  INVALID_PIX_DESTINATION: "Confira os dados do destinatário.",
  INVALID_RECIPIENT: "Confira os dados e escolha uma conta ativa de outro titular.",
  PIX_NOT_CANCELABLE: "O Pix mudou de estado. Atualize a situação.",
  PIX_NOT_FOUND: "Cobrança Pix não encontrada.",
  INVALID_CREDENTIALS: "E-mail ou senha inválidos.",
  EMAIL_NOT_VERIFIED: "Confirme seu e-mail antes de entrar.",
  ACCOUNT_UNAVAILABLE: "Esta conta está indisponível.",
  ACCESS_DENIED: "A API recusou esta operação.",
  INSUFFICIENT_ACCOUNT_FUNDS: "Saldo disponível insuficiente.",
  CLIENT_CODE_INVALID: "O código informado é inválido.",
  PAYMENT_REFUND_UNAVAILABLE: "O estorno está indisponível para este pagamento.",
  TOO_MANY_ATTEMPTS: "Muitas tentativas. Aguarde antes de tentar novamente.",
  API_UNAVAILABLE: "A API está indisponível no momento.",
};

export function errorMessage(error) {
  if (messages[error.code]) return messages[error.code];
  if (error.status === 401) return "Entre novamente para continuar.";
  if (error.status === 429) return messages.TOO_MANY_ATTEMPTS;
  if (error.status === 409) return "A operação entra em conflito com o estado atual.";
  if (error.status === 400 || error.status === 422) return "Confira os dados informados e tente novamente.";
  if (error.status >= 500 || error instanceof TypeError || error instanceof SyntaxError) return messages.API_UNAVAILABLE;
  if (error.name === "TimeoutError") return "O servidor demorou a responder. Confira a operação antes de tentar novamente.";
  return error instanceof ApiError ? "Não foi possível concluir a operação." : error.message;
}

export function idempotencyKey() {
  let body;
  let key;
  return (value) => {
    const next = JSON.stringify(value);
    if (next !== body) {
      body = next;
      key = crypto.randomUUID();
    }
    return key;
  };
}
export function publicPost(path, body) {
  return request(path, { method: "POST", body });
}

export function recipientKey(values, account) {
  const type = values.recipientType;
  let value = values.destination.trim();
  if (type === "EMAIL") {
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value)) {
      throw Error("Informe o e-mail cadastrado no SimuBank.");
    }
  } else if (type === "CPF") {
    if (!/^(?:\d{11}|\d{3}\.\d{3}\.\d{3}-\d{2})$/.test(value)) {
      throw Error("Informe o CPF com 11 dígitos.");
    }
    value = value.replace(/[.-]/g, "");
  } else if (type === "PHONE") {
    value = value.replace(/[() -]/g, "");
    if (!/^009\d{8}$/.test(value)) {
      throw Error("Use o telefone com DDD 00 exibido no painel do destinatário.");
    }
    if (value === account.phone) {
      throw Error("Escolha uma conta de outro titular.");
    }
  } else if (type === "RANDOM") {
    if (!/^[\da-f]{8}-(?:[\da-f]{4}-){3}[\da-f]{12}$/i.test(value)) {
      throw Error("Confira a chave aleatória do destinatário.");
    }
    value = value.toLowerCase();
    if (value === account.randomKey) {
      throw Error("Escolha uma conta de outro titular.");
    }
  } else {
    throw Error("Escolha o tipo de identificação.");
  }
  return { type, value };
}
