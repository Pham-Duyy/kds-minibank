// Man hinh cua TELLER va ADMIN: khach hang, tai khoan, nap rut; rieng ADMIN: trang thai tai khoan, giao dich vien.
// An nut chi de de dung. Quyen do backend kiem tra.
import { accountCard } from './account-card.js';
import { api, session } from './api.js';
import {
  accountNumber, alertBox, AMOUNT_ERROR, amountField, avatar, confirmDialog, details, field, form, h, invalid, money,
  pageOf, pager, parseAmount, passwordDialog, plainDate, statusBadge,
} from './dom.js';
import { historyScreen, transactionScreen } from './history.js';
import { icon } from './icons.js';
import { messageOf } from './messages.js';
import { confirmOrder, hasUncertainOrder, uncertainNotice, uncertainScreen } from './money-order.js';
import { kpi, logsScreen, overviewScreen } from './report.js';
import { currentScreen, go, load, render, setFlash, show } from './view.js';

const MAX_OPEN_ACCOUNTS = 3;
const isAdmin = () => session().role === 'ADMIN';

/** Ten dang tim, giu trong bo nho de ten khach khong nam trong lich su trinh duyet. */
let search = { username: null, name: '' };

export function staffScreen(path, query) {
  const id = (pattern) => path.match(pattern)?.[1];
  if (path === '/order' && hasUncertainOrder()) return uncertainScreen();
  if (path === '/customers/new') return registerScreen();
  const customerId = id(/^\/customers\/(\d+)$/);
  if (customerId) return customerDetailScreen(customerId);
  const transactionId = id(/^\/transactions\/(\d+)$/);
  if (transactionId) return transactionScreen(transactionId);
  const cash = path.match(/^\/accounts\/(\d+)\/(deposit|withdrawal)$/);
  if (cash) return hasUncertainOrder() ? uncertainScreen() : cashScreen(cash[1], cash[2]);
  const accountId = id(/^\/accounts\/(\d+)$/);
  if (accountId) return historyScreen(accountId, query, accountPanel);
  const statusId = id(/^\/accounts\/(\d+)\/status$/);
  if (statusId || /^\/(staff(\/new)?|logs)$/.test(path)) {
    if (!isAdmin()) return show('Không có quyền', alertBox(messageOf({ code: 'ACCESS_DENIED' })));
    if (path === '/logs') return logsScreen(query);
    if (statusId) return accountStatusScreen(statusId, query.get('to'));
    return path === '/staff' ? staffListScreen(query) : createStaffScreen();
  }
  // Trang chinh cua ADMIN la Tong quan, cua TELLER la danh sach khach hang
  return isAdmin() && !/^\/customers$/.test(path) ? overviewScreen() : customersScreen(query);
}

/** Cac API tao moi khong co Idempotency-Key: khong biet ket qua thi noi ro cach kiem tra, khong tu gui lai. */
async function orExplain(request, text) {
  try {
    return await request;
  } catch (e) {
    if (e.uncertain && session()) throw invalid(text);
    throw e;
  }
}

/** Thao tac bang nut tren man hinh hien tai: khoa nut khi dang gui, loi hien ngay canh nut. */
function actionButton(text, run, props = {}) {
  const error = h('div', { class: 'action-error' });
  const button = h('button', {
    class: 'btn',
    type: 'button',
    ...props,
    async onclick() {
      button.disabled = true;
      error.replaceChildren();
      try {
        await run();
      } catch (e) {
        error.replaceChildren(alertBox(e.text || messageOf(e)));
      } finally {
        button.disabled = false;
      }
    },
  }, text);
  return h('div', { class: 'action' }, button, error);
}

// ---------- Khach hang (UC-02, UC-03, UC-04, UC-14) ----------

/** 10 chu so la so tai khoan, 12 chu so la CCCD: tim chinh xac roi mo thang trang cua khach. */
async function openByNumber(digits) {
  if (digits.length !== 10 && digits.length !== 12) {
    throw invalid('Số tài khoản có 10 chữ số, CCCD có 12 chữ số. Hãy kiểm tra lại.');
  }
  const mine = currentScreen();
  const byAccount = digits.length === 10;
  const result = await api.searchCustomer(byAccount ? { accountNumber: digits } : { idNumber: digits });
  if (mine !== currentScreen()) return;
  if (result.items.length === 0) {
    throw invalid(byAccount ? 'Không có khách nào có số tài khoản này.' : 'Không có khách nào có số CCCD này.');
  }
  go(`#/customers/${result.items[0].id}`);
}

/** Gio het han doc tu token, chi de hien thi; het phien hay chua do backend quyet dinh. */
function sessionEnd() {
  const payload = session().token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
  return new Date(JSON.parse(atob(payload)).exp * 1000)
    .toLocaleTimeString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', hour: '2-digit', minute: '2-digit' });
}

/** So giao dich vien tai rieng: loi o day khong duoc chan viec phuc vu khach. */
function staffKpi() {
  const count = h('span', {}, '…');
  api.staff(0).then((result) => { count.textContent = result.totalItems; }, (e) => {
    if (!e.code) throw e;
    count.textContent = '—';
  });
  return kpi('badge', 'Giao dịch viên', count, h('a', { href: '#/staff' }, 'Xem danh sách'));
}

const customerKpis = (total) => h('section', { class: 'kpis', 'aria-label': 'Tổng quan' },
  kpi('users', search.name ? 'Khách tìm thấy' : 'Tổng số khách hàng', String(total),
    search.name ? `Tên chứa “${search.name}”` : 'Đã đăng ký tại MiniBank'),
  isAdmin() && staffKpi(),
  kpi('clock', 'Phiên làm việc', `đến ${sessionEnd()}`, 'Hết giờ thì đăng nhập lại'),
  h('a', { class: 'card kpi kpi-action', href: '#/customers/new' }, h('span', { class: 'kpi-icon' }, icon('userPlus')),
    h('div', {}, h('p', { class: 'kpi-value' }, 'Đăng ký khách hàng'), h('p', { class: 'hint' }, 'Tạo hồ sơ mới'))));

function customersScreen(query) {
  if (search.username !== session().username) search = { username: session().username, name: '' };
  const page = pageOf(query);
  return load('Khách hàng', () => api.customers(search.name, page), (result) => {
    const name = h('input', { id: 'name', type: 'search', maxlength: 100, autocomplete: 'off', value: search.name });
    const error = h('div', { class: 'form-error' });
    const button = h('button', { class: 'btn btn-primary', type: 'submit' }, icon('search'), 'Tìm');
    const showAll = h('button', {
      class: 'btn', type: 'button', onclick() {
        search.name = '';
        go('#/customers');
      },
    }, 'Xem tất cả');
    const results = h('div', { class: 'results' },
      result.items.length === 0
        ? h('section', { class: 'card empty' }, h('h2', {}, 'Không tìm thấy khách hàng'),
          h('p', {}, search.name ? `Không có khách nào tên chứa “${search.name}”.` : 'Chưa có khách hàng nào.'))
        : h('ul', { class: 'card entries clients' }, result.items.map((c) => h('li', {},
          h('a', { href: `#/customers/${c.id}` },
            avatar(c.fullName, c.id),
            h('span', { class: 'entry-main' }, h('strong', {}, c.fullName), h('span', { class: 'muted' }, c.email)),
            h('span', { class: 'entry-amount num' }, h('span', {}, `Sinh ${plainDate(c.dateOfBirth)}`),
              h('span', {}, `CCCD ••••${c.idNumber.slice(-4)}`)),
            h('span', { class: 'entry-more' }, h('span', {}, 'Xem chi tiết'), icon('arrowRight')))))),
      pager(page, result.totalPages, (p) => `#/customers?page=${p}`));
    show('Khách hàng', uncertainNotice(), customerKpis(result.totalItems),
      h('section', { class: 'card' },
        h('form', {
          class: 'search', role: 'search', async onsubmit(event) {
            event.preventDefault();
            if (button.disabled) return;
            error.replaceChildren();
            const digits = name.value.replace(/\s/g, '');
            if (!/^\d+$/.test(digits)) {
              search.name = name.value.trim();
              go('#/customers');
              return;
            }
            // Danh sach cua lan tim ten truoc de bi nham la ket qua cua so vua nhap
            results.replaceChildren();
            button.disabled = true;
            try {
              await openByNumber(digits);
            } catch (e) {
              error.replaceChildren(alertBox(e.text || messageOf(e)));
            } finally {
              button.disabled = false;
            }
          },
        }, field('Họ tên, số tài khoản hoặc CCCD', name,
          'Họ tên không cần gõ dấu.'), button, showAll, error)),
      results);
  });
}

function registerScreen() {
  const input = (id, props) => h('input', { id, autocomplete: 'off', ...props });
  const fullName = input('fullName', { maxlength: 100 });
  const dateOfBirth = input('dateOfBirth', { type: 'date' });
  const idNumber = input('idNumber', { class: 'num', inputmode: 'numeric' });
  const phone = input('phone', { class: 'num', inputmode: 'tel' });
  const email = input('email', { type: 'email', maxlength: 100 });
  show('Đăng ký khách hàng', h('section', { class: 'card narrow' }, form([
    field('Họ tên', fullName), field('Ngày sinh', dateOfBirth, 'Khách phải đủ 18 tuổi.'),
    field('Số CCCD', idNumber, '12 chữ số.'), field('Số điện thoại', phone, '10 chữ số, bắt đầu bằng 0.'),
    field('Email', email, 'Khách dùng email này để đăng nhập.'),
  ], 'Đăng ký', async () => {
    const mine = currentScreen();
    const digits = (node) => node.value.replace(/\s/g, '');
    const body = {
      fullName: fullName.value.trim(), dateOfBirth: dateOfBirth.value, idNumber: digits(idNumber),
      phone: digits(phone), email: email.value.trim(),
    };
    if (!body.fullName) throw invalid('Hãy nhập họ tên.');
    if (!body.dateOfBirth) throw invalid('Hãy nhập ngày sinh hợp lệ.');
    if (!/^\d{12}$/.test(body.idNumber)) throw invalid('Số CCCD phải có đúng 12 chữ số.');
    if (!/^0\d{9}$/.test(body.phone)) throw invalid('Số điện thoại phải có 10 chữ số và bắt đầu bằng 0.');
    if (!/^[^\s@]+@[^\s@]+$/.test(body.email)) throw invalid('Email chưa đúng định dạng.');
    const created = await orExplain(api.registerCustomer(body),
      'Chưa rõ khách đã được đăng ký hay chưa. Hãy tìm khách theo CCCD trước khi gửi lại; nếu đã có thì cấp lại mật khẩu tạm.');
    await passwordDialog('Đã đăng ký khách hàng', created);
    if (mine === currentScreen()) go(`#/customers/${created.id}`);
  })), h('a', { class: 'back', href: '#/customers' }, 'Về danh sách khách hàng'));
}

function customerDetailScreen(customerId) {
  const fetchData = () => Promise.all([api.customer(customerId), api.customerAccounts(customerId)]);
  return load('Khách hàng', fetchData, ([customer, accounts]) => {
    const full = accounts.filter((a) => a.status !== 'CLOSED').length >= MAX_OPEN_ACCOUNTS;
    show(customer.fullName, uncertainNotice(), h('div', { class: 'split' },
      h('section', { class: 'card split-side' }, details([
        ['Ngày sinh', plainDate(customer.dateOfBirth), true], ['Số CCCD', customer.idNumber, true],
        ['Số điện thoại', customer.phone, true], ['Email, tên đăng nhập', customer.email],
      ]), actionButton('Cấp lại mật khẩu tạm', () => resetPassword(customer.fullName, () => api.resetCustomerPassword(customer.id)))),
      h('div', { class: 'split-main' }, h('div', { class: 'toolbar' }, h('h2', {}, 'Tài khoản'),
        actionButton('Mở tài khoản', () => openAccount(customer), { class: 'btn btn-primary', disabled: full })),
      full && h('p', { class: 'hint' }, 'Khách đã có đủ 3 tài khoản chưa đóng nên không mở thêm được.'),
      accounts.length === 0
        ? h('section', { class: 'card empty' }, h('p', {}, 'Khách chưa có tài khoản nào.'))
        : h('ul', { class: 'accounts' }, accounts.map((account) => accountCard(account, {
          actions: h('a', { class: 'btn', href: `#/accounts/${account.id}` }, account.status === 'CLOSED' ? 'Xem lịch sử' : 'Xem và giao dịch'),
        }))))),
      h('a', { class: 'back', href: '#/customers' }, 'Về danh sách khách hàng'));
  });
}

async function openAccount(customer) {
  const mine = currentScreen();
  if (!await confirmDialog('Mở tài khoản mới?', `Mở thêm một tài khoản thanh toán cho ${customer.fullName}.`, 'Mở tài khoản')) return;
  try {
    const account = await api.openAccount(customer.id);
    setFlash(`Đã mở tài khoản ${accountNumber(account.accountNumber)}.`);
  } catch (e) {
    if (!e.uncertain || !session()) throw e;
    setFlash('Chưa rõ tài khoản đã được mở hay chưa. Danh sách dưới đây vừa được tải lại; hãy kiểm tra trước khi mở thêm.', 'warning');
  }
  if (mine === currentScreen()) render();
}

/** UC-14, UC-18. Gui lai khong gay hai: chi mat khau moi nhat dung duoc. */
async function resetPassword(name, request) {
  if (!await confirmDialog('Cấp lại mật khẩu tạm?', `Mật khẩu hiện tại của ${name} mất hiệu lực ngay.`, 'Cấp lại')) return;
  const issued = await orExplain(request(),
    'Chưa nhận được mật khẩu tạm và mật khẩu cũ có thể đã mất hiệu lực. Hãy cấp lại lần nữa; chỉ mật khẩu mới nhất dùng được.');
  await passwordDialog('Đã cấp lại mật khẩu', issued);
}

// ---------- Tai khoan (UC-05, UC-06, UC-07, UC-11, UC-12) ----------

const accountPanel = {
  fetch: (account) => api.customer(account.customerId),
  back: (account) => h('a', { class: 'back', href: `#/customers/${account.customerId}` }, 'Về trang khách hàng'),
  view(account, customer) {
    const active = account.status === 'ACTIVE';
    const closed = account.status === 'CLOSED';
    const link = (suffix, text, kind = '') => h('a', { class: `btn ${kind}`, href: `#/accounts/${account.id}/${suffix}` }, text);
    const canClose = account.balance === 0;
    return h('section', { class: 'card' },
      details([['Chủ tài khoản', customer.fullName], ['Ngày sinh', plainDate(customer.dateOfBirth), true]]),
      closed ? h('p', { class: 'hint' }, 'Tài khoản đã đóng, chỉ xem được lịch sử.')
        : h('div', { class: 'actions' },
          active && link('deposit', 'Nạp tiền', 'btn-primary'), active && link('withdrawal', 'Rút tiền', 'btn-primary'),
          isAdmin() && (active ? link('status?to=LOCKED', 'Khóa tài khoản') : link('status?to=ACTIVE', 'Mở khóa')),
          isAdmin() && (canClose ? link('status?to=CLOSED', 'Đóng tài khoản')
            : h('button', { class: 'btn', type: 'button', disabled: true }, 'Đóng tài khoản'))),
      !closed && !active && !isAdmin() && h('p', { class: 'hint' }, 'Tài khoản đang bị khóa nên không nạp, rút được. Liên hệ quản trị viên để mở khóa.'),
      !closed && isAdmin() && !canClose && h('p', { class: 'hint' }, active
        ? 'Muốn đóng tài khoản, hãy rút hết tiền trước.'
        : 'Muốn đóng tài khoản, hãy mở khóa rồi rút hết tiền trước.'));
  },
};

const accountWithOwner = async (accountId) => {
  const account = await api.account(accountId);
  return { account, customer: await api.customer(account.customerId) };
};

function cashScreen(accountId, kind) {
  const title = kind === 'deposit' ? 'Nạp tiền' : 'Rút tiền';
  return load(title, () => accountWithOwner(accountId), (data) => cashForm(title, kind, data, {}));
}

function cashForm(title, kind, data, draft, error) {
  const { account, customer } = data;
  const back = { href: `#/accounts/${account.id}`, text: 'Về tài khoản' };
  const owner = [['Chủ tài khoản', customer.fullName], ['Số tài khoản', accountNumber(account.accountNumber), true]];
  if (account.status !== 'ACTIVE') {
    show(title, alertBox(messageOf({ code: 'ACCOUNT_NOT_ACTIVE' })), h('a', { class: 'back', href: back.href }, back.text));
    return;
  }
  const amount = amountField(draft.amount, 'Tối đa 1.000.000.000 ₫ mỗi lần.');
  const description = h('input', { id: 'description', maxlength: 255, autocomplete: 'off', value: draft.description || '' });
  show(title, h('section', { class: 'card narrow' }, error && alertBox(error),
    details([...owner, ['Số dư khi mở màn hình', money(account.balance), true]]),
    form([...amount.nodes, field('Nội dung (không bắt buộc)', description, 'Khách thấy nội dung này trong lịch sử giao dịch.')],
      'Tiếp tục', async () => {
        const value = parseAmount(amount.input.value);
        if (!value) throw invalid(AMOUNT_ERROR);
        const body = { amount: value, description: description.value.trim() || null };
        confirmOrder({
          kind, path: `/accounts/${account.id}/${kind}s`, body, amount: value, accountId: account.id,
          again: `#/accounts/${account.id}/${kind}`, back,
          rows: [...owner, body.description && ['Nội dung', body.description]].filter(Boolean),
        }, kind === 'deposit' ? 'Kiểm tra tên khách và đếm đủ tiền mặt trước khi xác nhận.'
          : 'Kiểm tra giấy tờ của khách trước khi xác nhận. Chỉ giao tiền khi màn hình báo thành công.',
        (e) => cashForm(title, kind, data, body, e));
      })), h('a', { class: 'back', href: back.href }, back.text));
}

const STATUS_ACTION = {
  LOCKED: { title: 'Khóa tài khoản', from: ['ACTIVE'], done: 'Đã khóa tài khoản.', note: 'Khách vẫn xem được số dư và lịch sử, nhưng không giao dịch được.' },
  ACTIVE: { title: 'Mở khóa tài khoản', from: ['LOCKED'], done: 'Đã mở khóa tài khoản.', note: 'Khách giao dịch lại được ngay.' },
  CLOSED: { title: 'Đóng tài khoản', from: ['ACTIVE', 'LOCKED'], done: 'Đã đóng tài khoản.', note: 'Tài khoản đã đóng không mở lại được.' },
};

function accountStatusScreen(accountId, status) {
  const action = STATUS_ACTION[status];
  const back = `#/accounts/${accountId}`;
  if (!action) return go(back);
  return load(action.title, () => accountWithOwner(accountId), ({ account, customer }) => {
    const backLink = h('a', { class: 'back', href: back }, 'Về tài khoản');
    const refused = !action.from.includes(account.status) ? 'INVALID_STATUS_TRANSITION'
      : status === 'CLOSED' && account.balance !== 0 && 'ACCOUNT_BALANCE_NOT_ZERO';
    if (refused) {
      show(action.title, alertBox(messageOf({ code: refused })), backLink);
      return;
    }
    const mine = currentScreen();
    const reason = h('input', { id: 'reason', maxlength: 255, autocomplete: 'off' });
    show(action.title, h('section', { class: 'card narrow' },
      details([['Chủ tài khoản', customer.fullName], ['Số tài khoản', accountNumber(account.accountNumber), true],
        ['Số dư', money(account.balance), true]]),
      alertBox(action.note, status === 'CLOSED' ? 'warning' : 'info'),
      form([field('Lý do (bắt buộc)', reason, 'Được lưu vào nhật ký cùng tên người thực hiện.')], action.title, async () => {
        if (!reason.value.trim()) throw invalid('Hãy nhập lý do.');
        try {
          await api.changeAccountStatus(account.id, status, reason.value.trim());
          setFlash(action.done);
        } catch (e) {
          if (!e.uncertain || !session()) throw e;
          setFlash('Chưa rõ trạng thái đã đổi hay chưa. Trạng thái dưới đây vừa được tải lại.', 'warning');
        }
        if (mine === currentScreen()) go(back);
      })), backLink);
  });
}

// ---------- Giao dich vien, chi ADMIN (UC-15 den UC-18) ----------

function staffListScreen(query) {
  const page = pageOf(query);
  return load('Giao dịch viên', () => api.staff(page), (result) => {
    show('Giao dịch viên',
      h('div', { class: 'toolbar' }, h('p', { class: 'muted' }, 'Người bị khóa mất quyền truy cập ngay lập tức.'),
        h('a', { class: 'btn btn-primary', href: '#/staff/new' }, icon('userPlus'), 'Tạo giao dịch viên')),
      result.items.length === 0
        ? h('section', { class: 'card empty' }, h('p', {}, 'Chưa có giao dịch viên nào.'))
        : h('ul', { class: 'card people' }, result.items.map((s) => h('li', {}, avatar(s.fullName || s.username, s.id),
          h('div', { class: 'entry-main' }, h('strong', { class: 'person' }, s.fullName || s.username),
            h('span', { class: 'muted' }, s.username)), statusBadge(s.status),
          h('div', { class: 'actions' },
            actionButton(s.status === 'ACTIVE' ? 'Khóa' : 'Mở khóa', () => changeStaffStatus(s)),
            actionButton('Cấp lại mật khẩu', () => resetPassword(s.username, () => api.resetStaffPassword(s.id))))))),
      pager(page, result.totalPages, (p) => `#/staff?page=${p}`));
  });
}

async function changeStaffStatus(person) {
  const mine = currentScreen();
  const lock = person.status === 'ACTIVE';
  if (!await confirmDialog(lock ? 'Khóa giao dịch viên?' : 'Mở khóa giao dịch viên?', lock
    ? `${person.username} không đăng nhập được nữa và phiên đang mở bị chặn ngay.`
    : `${person.username} đăng nhập lại được bằng mật khẩu hiện có.`, lock ? 'Khóa' : 'Mở khóa')) return;
  try {
    await api.changeStaffStatus(person.id, lock ? 'DISABLED' : 'ACTIVE');
    setFlash(`Đã ${lock ? 'khóa' : 'mở khóa'} ${person.username}.`);
  } catch (e) {
    if (!e.uncertain || !session()) throw e;
    setFlash('Chưa rõ trạng thái đã đổi hay chưa. Danh sách dưới đây vừa được tải lại.', 'warning');
  }
  if (mine === currentScreen()) render();
}

function createStaffScreen() {
  const username = h('input', { id: 'username', maxlength: 50, autocomplete: 'off', autocapitalize: 'none', spellcheck: 'false' });
  const fullName = h('input', { id: 'fullName', maxlength: 100, autocomplete: 'off' });
  show('Tạo giao dịch viên', h('section', { class: 'card narrow' }, form([
    field('Họ tên', fullName),
    field('Tên đăng nhập', username, '3–50 ký tự: chữ thường không dấu, chữ số, dấu . _ -'),
  ], 'Tạo giao dịch viên', async () => {
    const mine = currentScreen();
    const body = { username: username.value.trim(), fullName: fullName.value.trim() };
    if (!body.fullName) throw invalid('Hãy nhập họ tên.');
    if (!/^[a-z0-9._-]{3,50}$/.test(body.username)) {
      throw invalid('Tên đăng nhập cần 3–50 ký tự, chỉ gồm chữ thường không dấu, chữ số và dấu . _ -');
    }
    const created = await orExplain(api.createStaff(body),
      'Chưa rõ tài khoản đã được tạo hay chưa. Hãy xem danh sách giao dịch viên trước khi gửi lại; nếu đã có thì cấp lại mật khẩu.');
    await passwordDialog('Đã tạo giao dịch viên', created);
    if (mine === currentScreen()) go('#/staff');
  })), h('a', { class: 'back', href: '#/staff' }, 'Về danh sách giao dịch viên'));
}
