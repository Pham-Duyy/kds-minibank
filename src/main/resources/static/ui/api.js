// Goi REST API va giu phien dang nhap trong sessionStorage: tai lai trang van con, dong tab thi mat.
const SESSION = 'minibank.session';
const PENDING = 'minibank.pendingOrder';
const HIDE_BALANCES = 'minibank.hideBalances';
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

/** Lenh tien da gui ma chua ro ket qua (xem money-order.js). Giu qua tai lai trang va het phien. */
export const pendingOrder = () => read(PENDING);
export const savePendingOrder = (value) => write(PENDING, value);

/** Khach chon an so du: chi luu co hay khong, khong luu so du. */
export const balancesHidden = () => read(HIDE_BALANCES) === true;
export const saveBalancesHidden = (hidden) => write(HIDE_BALANCES, hidden || null);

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
    // 204: thanh cong va khong co noi dung
    data = response.status === 204 ? null : await response.json();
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

async function allPages(path) {
  const items = [];
  for (let page = 0, pages = 1; page < pages; page++) {
    const result = await call('GET', `${path}?page=${page}&size=100`);
    items.push(...result.items);
    pages = result.totalPages;
  }
  return items;
}

export const api = {
  login: (username, password) => call('POST', '/auth/login', { body: { username, password } }),
  changePassword: (currentPassword, newPassword) =>
    call('POST', '/auth/change-password', { body: { currentPassword, newPassword } }),
  myAccounts: () => allPages('/accounts'),
  account: (accountId) => call('GET', `/accounts/${id(accountId)}`),
  history: (accountId, month, page) =>
    call('GET', `/accounts/${id(accountId)}/transactions?${new URLSearchParams({ ...(month && { month }), page, size: 20 })}`),
  recent: (accountId, size) => call('GET', `/accounts/${id(accountId)}/transactions?page=0&size=${size}`),
  transaction: (transactionId) => call('GET', `/transactions/${id(transactionId)}`),
  /** Nap, rut, chuyen tien. */
  order: (path, key, body) => call('POST', path, { body, headers: { 'Idempotency-Key': key } }),

  lookupRecipient: (number) => call('GET', `/recipients/lookup?${new URLSearchParams({ accountNumber: number })}`),
  recipients: (page) => call('GET', `/recipients?page=${page}&size=20`),
  allRecipients: () => allPages('/recipients'),
  saveRecipient: (number, nickname) => call('POST', '/recipients', { body: { accountNumber: number, nickname } }),
  deleteRecipient: (recipientId) => call('DELETE', `/recipients/${id(recipientId)}`),

  customers: (name, page) => call('GET', `/customers?${new URLSearchParams({ ...(name && { name }), page, size: 20 })}`),
  /** body: { accountNumber } hoac { idNumber }; gui trong body de CCCD khong nam tren URL. */
  searchCustomer: (body) => call('POST', '/customers/search', { body }),
  customer: (customerId) => call('GET', `/customers/${id(customerId)}`),
  customerAccounts: (customerId) => allPages(`/customers/${id(customerId)}/accounts`),
  registerCustomer: (body) => call('POST', '/customers', { body }),
  resetCustomerPassword: (customerId) => call('POST', `/customers/${id(customerId)}/reset-password`),
  openAccount: (customerId) => call('POST', '/accounts', { body: { customerId } }),
  changeAccountStatus: (accountId, status, reason) =>
    call('PATCH', `/accounts/${id(accountId)}`, { body: { status, reason } }),

  overview: (days) => call('GET', `/reports/overview?days=${days}`),
  statusLogs: (month, page, size = 20) =>
    call('GET', `/account-status-logs?${new URLSearchParams({ ...(month && { month }), page, size })}`),

  staff: (page) => call('GET', `/staff?page=${page}&size=20`),
  createStaff: (body) => call('POST', '/staff', { body }),
  changeStaffStatus: (staffId, status) => call('PATCH', `/staff/${id(staffId)}`, { body: { status } }),
  resetStaffPassword: (staffId) => call('POST', `/staff/${id(staffId)}/reset-password`),
};
