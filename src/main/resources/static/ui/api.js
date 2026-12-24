// Goi REST API va giu phien dang nhap trong sessionStorage: tai lai trang van con, dong tab thi mat.
const SESSION = 'minibank.session';
const PENDING = 'minibank.pendingTransfer';
const TIMEOUT_MS = 20000;

export class ApiError extends Error {
  /** uncertain: khong biet may chu da xu ly yeu cau hay chua. */
  constructor(code, uncertain) {
    super(code);
    this.code = code;
    this.uncertain = uncertain;
  }
}

function read(key) {
  try {
    return JSON.parse(sessionStorage.getItem(key));
  } catch {
    return null;
  }
}

function write(key, value) {
  if (value === null) sessionStorage.removeItem(key);
  else sessionStorage.setItem(key, JSON.stringify(value));
}

/** { username, token, role, mustChangePassword } hoac null */
export const session = () => read(SESSION);
export const saveSession = (value) => write(SESSION, value);

/** Lenh chuyen da gui hoac sap gui: { username, key, body, uncertain }. Giu qua tai lai trang va het phien. */
export const pendingTransfer = () => read(PENDING);
export const savePendingTransfer = (value) => write(PENDING, value);

let onExpired = () => {};
export const whenSessionExpires = (callback) => { onExpired = callback; };

async function call(method, path, { body, headers = {} } = {}) {
  const token = session()?.token;
  const init = { method, headers: { Accept: 'application/json', ...headers }, signal: AbortSignal.timeout(TIMEOUT_MS) };
  if (token && path !== '/auth/login') init.headers.Authorization = `Bearer ${token}`;
  if (body) {
    init.headers['Content-Type'] = 'application/json';
    init.body = JSON.stringify(body);
  }
  let response;
  let data;
  try {
    response = await fetch(path, init);
    data = await response.json();
  } catch {
    // Mat mang, qua gio, hoac dut giua chung khi dang doc ket qua
    throw new ApiError('NETWORK', true);
  }
  if (response.ok) return data;
  // Token cu het han sau khi da dang nhap lai thi khong duoc xoa phien moi
  if (data.errorCode === 'UNAUTHENTICATED' && token === session()?.token) onExpired();
  throw new ApiError(data.errorCode, response.status >= 500 || response.status === 401);
}

const id = encodeURIComponent;

export const api = {
  login: (username, password) => call('POST', '/auth/login', { body: { username, password } }),
  changePassword: (currentPassword, newPassword) =>
    call('POST', '/auth/change-password', { body: { currentPassword, newPassword } }),
  async myAccounts() {
    const items = [];
    for (let page = 0, pages = 1; page < pages; page++) {
      const result = await call('GET', `/accounts?page=${page}&size=100`);
      items.push(...result.items);
      pages = result.totalPages;
    }
    return items;
  },
  account: (accountId) => call('GET', `/accounts/${id(accountId)}`),
  history: (accountId, month, page) =>
    call('GET', `/accounts/${id(accountId)}/transactions?${new URLSearchParams({ ...(month && { month }), page, size: 20 })}`),
  transaction: (transactionId) => call('GET', `/transactions/${id(transactionId)}`),
  transfer: (key, body) => call('POST', '/transfers', { body, headers: { 'Idempotency-Key': key } }),
};
