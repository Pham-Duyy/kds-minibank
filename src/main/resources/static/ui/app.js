import { api, pendingTransfer, savePendingTransfer, saveSession, session, whenSessionExpires } from './api.js';
import { messageOf } from './messages.js';

const root = document.getElementById('app');
const ZONE = 'Asia/Ho_Chi_Minh';
const STATUS = { ACTIVE: 'Đang hoạt động', LOCKED: 'Đang bị khóa', CLOSED: 'Đã đóng' };
const TYPE = { DEPOSIT: 'Nạp tiền', WITHDRAWAL: 'Rút tiền', TRANSFER: 'Chuyển tiền' };

let notice = '';
let lastUsername = '';
/** Tang moi lan chuyen man hinh, de ket qua den muon cua man hinh cu khong ghi de man hinh moi. */
let screen = 0;

// ---------- Tien ich ----------

/** Tao phan tu. Chuoi luon thanh text node, nen du lieu nguoi dung khong bao gio thanh HTML. */
function h(tag, props = {}, ...children) {
  const node = document.createElement(tag);
  for (const [name, value] of Object.entries(props)) {
    if (value === undefined || value === null || value === false) continue;
    if (name.startsWith('on')) node.addEventListener(name.slice(2), value);
    else node.setAttribute(name, value === true ? '' : value);
  }
  node.append(...children.flat().filter((child) => child !== null && child !== undefined && child !== false));
  return node;
}

const money = (value) => `${new Intl.NumberFormat('vi-VN').format(value)}\u00a0₫`;
const signedMoney = (value) => (value > 0 ? '+' : '−') + money(Math.abs(value));
const accountNumber = (value) => value.replace(/^(\d{4})(\d{3})(\d{3})$/, '$1\u00a0$2\u00a0$3');
const dateTime = (value) => new Intl.DateTimeFormat('vi-VN', {
  timeZone: ZONE, day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit',
}).format(new Date(value));

/** "2026-12" theo gio Viet Nam (BR-18). */
function monthOf(value) {
  const parts = new Intl.DateTimeFormat('en-CA', { timeZone: ZONE, year: 'numeric', month: '2-digit' })
    .formatToParts(new Date(value));
  const part = (type) => parts.find((p) => p.type === type).value;
  return `${part('year')}-${part('month')}`;
}

/** Moi thang tu luc mo tai khoan toi nay, moi nhat truoc. */
function monthsSince(createdAt) {
  const first = monthOf(createdAt);
  const months = [];
  let [year, month] = monthOf(Date.now()).split('-').map(Number);
  for (;;) {
    const current = `${year}-${String(month).padStart(2, '0')}`;
    if (current < first) return months;
    months.push(current);
    month -= 1;
    if (month === 0) {
      month = 12;
      year -= 1;
    }
  }
}

/**
 * Chi nhan "1500000" hoac "1.500.000". Khong tu bo dau cham: "1000.5" se thanh 10005 va chuyen nham tien.
 * Tra null neu khong hop le.
 */
function parseAmount(text) {
  const value = text.trim();
  if (!/^(\d+|\d{1,3}(\.\d{3})+)$/.test(value)) return null;
  const amount = Number(value.replaceAll('.', ''));
  return amount > 0 && amount <= 1_000_000_000 ? amount : null;
}

const go = (hash) => {
  if (location.hash === hash) render();
  else location.hash = hash;
};

const alertBox = (text, kind = 'error') =>
  h('p', { class: `alert alert-${kind}`, role: kind === 'error' ? 'alert' : 'status' }, text);

function field(label, input, hint) {
  const hintId = `${input.id}-hint`;
  if (hint) input.setAttribute('aria-describedby', hintId);
  return h('div', { class: 'field' }, h('label', { for: input.id }, label), input,
    hint && h('p', { class: 'hint', id: hintId }, hint));
}

/** Form chan gui hai lan va hien loi ngay tren nut. submit nem ApiError hoac Error co code. */
function form(fields, buttonText, submit) {
  const error = h('div', { class: 'form-error' });
  const button = h('button', { class: 'btn btn-primary', type: 'submit' }, buttonText);
  const node = h('form', {
    method: 'post',
    novalidate: true,
    async onsubmit(event) {
      event.preventDefault();
      if (button.disabled) return;
      button.disabled = true;
      button.textContent = 'Đang xử lý…';
      error.replaceChildren();
      try {
        await submit();
      } catch (e) {
        error.replaceChildren(alertBox(e.text || messageOf(e)));
      } finally {
        button.disabled = false;
        button.textContent = buttonText;
      }
    },
  }, fields, error, button);
  return node;
}

const sameUser = (a, b) => a.toLowerCase() === b.toLowerCase();
const invalid = (text) => Object.assign(new Error(text), { text });

// ---------- Khung trang ----------

const brand = () => h('span', { class: 'brand' }, h('img', { src: '/ui/favicon.svg', alt: '', width: 32, height: 32 }), 'MiniBank');

function show(title, ...content) {
  document.title = `${title} · MiniBank`;
  const heading = h('h1', { tabindex: '-1' }, title);
  const current = session();
  if (!current || current.mustChangePassword) {
    root.replaceChildren(h('main', { class: 'gate' }, brand(),
      h('section', { class: 'card gate-card' }, heading, ...content)));
  } else {
    root.replaceChildren(header(current), h('main', { class: 'page' }, heading, ...content));
  }
  window.scrollTo(0, 0);
  heading.focus({ preventScroll: true });
}

function header(current) {
  const path = location.hash.split('?')[0];
  const link = (hash, text, active) =>
    h('a', { href: hash, 'aria-current': active ? 'page' : undefined }, text);
  const customer = current.role === 'CUSTOMER';
  return h('header', { class: 'topbar' }, h('div', { class: 'topbar-inner' },
    h('a', { href: '#/', class: 'brand-link', 'aria-label': 'MiniBank, về trang chính' }, brand()),
    h('nav', { 'aria-label': 'Chức năng chính' },
      customer && link('#/', 'Tài khoản', !/^#\/(transfer|password)/.test(path)),
      customer && link('#/transfer', 'Chuyển tiền', path === '#/transfer'),
      link('#/password', 'Mật khẩu', path === '#/password')),
    h('div', { class: 'user' }, h('span', { class: 'username', title: current.username }, current.username),
      h('button', { class: 'btn btn-quiet', type: 'button', onclick: logout }, 'Đăng xuất'))));
}

function logout() {
  if (pendingTransfer()?.uncertain
    && !window.confirm('Có một lệnh chuyển tiền chưa rõ kết quả. Đăng xuất thì không thử lại lệnh đó được nữa. Vẫn đăng xuất?')) {
    return;
  }
  savePendingTransfer(null);
  saveSession(null);
  lastUsername = '';
  notice = '';
  go('#/');
}

whenSessionExpires(() => {
  if (!session()) return;
  lastUsername = session().username;
  saveSession(null);
  notice = 'Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại để tiếp tục.';
  render();
});

/** Man hinh can tai du lieu: hien khung cho, roi noi dung hoac loi kem nut thu lai. */
async function load(title, fetchData, view) {
  const mine = screen;
  show(title, h('p', { class: 'loading', role: 'status' }, 'Đang tải…'));
  try {
    const data = await fetchData();
    if (mine === screen) view(data);
  } catch (e) {
    if (mine !== screen) return;
    if (!e.code) throw e;
    show(title, alertBox(messageOf(e)), h('div', { class: 'actions' },
      h('button', { class: 'btn btn-primary', type: 'button', onclick: render }, 'Thử lại'),
      h('a', { class: 'btn', href: '#/' }, 'Về danh sách tài khoản')));
  }
}

// ---------- Dang nhap, mat khau ----------

function loginScreen() {
  const username = h('input', { id: 'username', name: 'username', autocomplete: 'username', autocapitalize: 'none', spellcheck: 'false', value: lastUsername });
  const password = h('input', { id: 'password', name: 'password', type: 'password', autocomplete: 'current-password' });
  show('Đăng nhập', h('p', { class: 'lead' }, 'Khách hàng dùng email đã đăng ký tại quầy.'),
    notice && alertBox(notice, 'info'),
    form([field('Tên đăng nhập', username), field('Mật khẩu', password)], 'Đăng nhập', async () => {
      const name = username.value.trim();
      if (!name || !password.value) throw invalid('Hãy nhập tên đăng nhập và mật khẩu.');
      const result = await api.login(name, password.value);
      notice = '';
      // Lenh chuyen dang do chi thuoc ve nguoi da tao no
      if (pendingTransfer() && !sameUser(pendingTransfer().username, name)) savePendingTransfer(null);
      saveSession({ username: name, token: result.accessToken, role: result.role, mustChangePassword: result.mustChangePassword });
      // Cung nguoi dang nhap lai sau khi het phien thi quay ve dung man hinh cu
      if (sameUser(lastUsername, name)) render();
      else go('#/');
    }));
  (lastUsername ? password : username).focus();
}

function passwordScreen() {
  const forced = session().mustChangePassword;
  const input = (id, autocomplete) => h('input', { id, name: id, type: 'password', autocomplete });
  const current = input('current', 'current-password');
  const next = input('next', 'new-password');
  const again = input('again', 'new-password');
  const passwordForm = form([
    field(forced ? 'Mật khẩu tạm' : 'Mật khẩu hiện tại', current),
    field('Mật khẩu mới', next, 'Ít nhất 8 ký tự, có cả chữ và số.'),
    field('Nhập lại mật khẩu mới', again),
  ], 'Đổi mật khẩu', async () => {
    if (!current.value || !next.value) throw invalid('Hãy nhập đủ các ô mật khẩu.');
    if (next.value !== again.value) throw invalid('Hai lần nhập mật khẩu mới không giống nhau.');
    const result = await api.changePassword(current.value, next.value);
    saveSession({ ...session(), token: result.accessToken, mustChangePassword: false });
    if (forced) return go('#/');
    show('Đổi mật khẩu', alertBox('Đã đổi mật khẩu. Lần sau hãy đăng nhập bằng mật khẩu mới.', 'success'),
      h('div', { class: 'actions' }, h('a', { class: 'btn btn-primary', href: '#/' }, 'Về trang chính')));
  });
  if (forced) {
    show('Đặt mật khẩu mới', h('p', { class: 'lead' }, 'Bạn đang dùng mật khẩu tạm. Hãy đặt mật khẩu của riêng bạn để tiếp tục.'),
      passwordForm, h('button', { class: 'btn btn-quiet', type: 'button', onclick: logout }, 'Đăng xuất'));
  } else {
    show('Đổi mật khẩu', h('section', { class: 'card narrow' }, passwordForm));
  }
}

function staffScreen() {
  show('Dành cho khách hàng', h('section', { class: 'card narrow' },
    h('p', {}, 'Màn hình cho nhân viên chưa có trên web. Hiện nhân viên dùng các chức năng qua API, ví dụ bằng bộ Postman trong dự án.')));
}

// ---------- Tai khoan va giao dich ----------

const statusBadge = (status) => h('span', { class: `badge badge-${status.toLowerCase()}` }, STATUS[status]);

function pendingNotice() {
  return pendingTransfer()?.uncertain && h('p', { class: 'alert alert-warning', role: 'status' },
    'Có một lệnh chuyển tiền chưa rõ kết quả. ', h('a', { href: '#/transfer' }, 'Kiểm tra lệnh này'));
}

function accountsScreen() {
  return load('Tài khoản của tôi', api.myAccounts, (accounts) => {
    if (accounts.length === 0) {
      show('Tài khoản của tôi', h('section', { class: 'card empty' }, h('h2', {}, 'Bạn chưa có tài khoản nào'),
        h('p', {}, 'Hãy đến quầy MiniBank để mở tài khoản thanh toán.')));
      return;
    }
    const total = accounts.reduce((sum, account) => sum + account.balance, 0);
    show('Tài khoản của tôi', pendingNotice(),
      h('section', { class: 'total' }, h('p', {}, 'Tổng số dư'), h('p', { class: 'total-amount num' }, money(total))),
      h('ul', { class: 'accounts' }, accounts.map((account) => h('li', { class: 'card account' },
        h('div', { class: 'account-head' }, h('span', { class: 'num account-number' }, accountNumber(account.accountNumber)),
          statusBadge(account.status)),
        h('p', { class: 'account-balance num' }, money(account.balance)),
        h('div', { class: 'actions' },
          h('a', { class: 'btn', href: `#/accounts/${account.id}` }, 'Lịch sử'),
          account.status === 'ACTIVE' && h('a', { class: 'btn btn-primary', href: `#/transfer?from=${account.id}` }, 'Chuyển tiền'))))));
  });
}

function historyScreen(accountId, query) {
  const month = query.get('month') || '';
  const page = Math.max(0, Number.parseInt(query.get('page'), 10) || 0);
  const to = (m, p) => `#/accounts/${accountId}?${new URLSearchParams({ ...(m && { month: m }), page: p })}`;
  return load('Lịch sử giao dịch', () => Promise.all([api.account(accountId), api.history(accountId, month, page)]), ([account, history]) => {
    const months = monthsSince(account.createdAt);
    if (month && !months.includes(month)) months.push(month);
    const picker = h('select', { id: 'month', onchange: (e) => go(to(e.target.value, 0)) },
      h('option', { value: '' }, 'Tất cả'),
      months.map((m) => h('option', { value: m, selected: m === month }, `Tháng ${m.slice(5)}/${m.slice(0, 4)}`)));
    show('Lịch sử giao dịch',
      h('section', { class: 'card summary' },
        h('div', {}, h('p', { class: 'num account-number' }, accountNumber(account.accountNumber)), statusBadge(account.status)),
        h('p', { class: 'account-balance num' }, money(account.balance))),
      h('div', { class: 'filter' }, h('label', { for: 'month' }, 'Thời gian'), picker),
      history.items.length === 0
        ? h('section', { class: 'card empty' }, h('h2', {}, 'Không có giao dịch'),
          h('p', {}, month ? 'Tháng này tài khoản không phát sinh giao dịch.' : 'Tài khoản chưa phát sinh giao dịch nào.'))
        : h('ul', { class: 'card entries' }, history.items.map((item) => h('li', {},
          h('a', { href: `#/transactions/${item.transactionId}` },
            h('span', { class: 'entry-main' }, h('strong', {}, entryTitle(item)),
              item.description && h('span', { class: 'entry-note' }, item.description),
              h('time', { datetime: item.createdAt }, dateTime(item.createdAt))),
            h('span', { class: 'entry-amount num' }, h('strong', { class: item.amount > 0 ? 'in' : 'out' }, signedMoney(item.amount)),
              h('span', {}, `Số dư ${money(item.balanceAfter)}`)))))),
      history.totalPages > 1 && h('nav', { class: 'pager', 'aria-label': 'Phân trang' },
        page > 0 ? h('a', { class: 'btn', href: to(month, page - 1) }, 'Mới hơn') : h('span'),
        h('span', { class: 'num' }, `Trang ${page + 1} / ${history.totalPages}`),
        page + 1 < history.totalPages ? h('a', { class: 'btn', href: to(month, page + 1) }, 'Cũ hơn') : h('span')),
      h('a', { class: 'back', href: '#/' }, 'Về danh sách tài khoản'));
  });
}

const entryTitle = (item) => (item.type !== 'TRANSFER' ? TYPE[item.type] : item.amount > 0 ? 'Nhận chuyển khoản' : 'Chuyển tiền đi');

const details = (rows) => h('dl', { class: 'details' }, rows.filter(Boolean).map(([name, value, numeric]) =>
  h('div', {}, h('dt', {}, name), h('dd', { class: numeric ? 'num' : undefined }, value))));

function transactionScreen(transactionId) {
  return load('Chi tiết giao dịch', () => api.transaction(transactionId), (t) => {
    const balance = (side) => side && side.balanceAfter !== null
      && [`Số dư ${accountNumber(side.accountNumber)} sau giao dịch`, money(side.balanceAfter), true];
    show('Chi tiết giao dịch', h('section', { class: 'card narrow' },
      h('p', { class: 'detail-type' }, TYPE[t.type]), h('p', { class: 'detail-amount num' }, money(t.amount)),
      details([
        ['Thời gian', dateTime(t.createdAt), true],
        t.from && ['Từ tài khoản', accountNumber(t.from.accountNumber), true],
        t.to && ['Đến tài khoản', accountNumber(t.to.accountNumber), true],
        t.description && ['Nội dung', t.description],
        balance(t.from), balance(t.to),
        ['Mã giao dịch', String(t.transactionId), true],
      ])),
    h('button', { class: 'back', type: 'button', onclick: () => history.back() }, 'Quay lại'));
  });
}

// ---------- Chuyen tien ----------

function transferScreen(query) {
  const pending = pendingTransfer();
  // Chua ro ket qua thi khong cho tao lenh moi, de khong chuyen hai lan
  if (pending?.uncertain) {
    uncertainScreen(pending);
    return undefined;
  }
  return load('Chuyển tiền', api.myAccounts, (accounts) => transferForm(accounts.filter((a) => a.status === 'ACTIVE'),
    { fromAccountId: Number(query.get('from')) }));
}

function transferForm(accounts, draft, error) {
  if (accounts.length === 0) {
    show('Chuyển tiền', h('section', { class: 'card empty' }, h('h2', {}, 'Không có tài khoản nào chuyển được tiền'),
      h('p', {}, 'Bạn cần ít nhất một tài khoản đang hoạt động.')));
    return;
  }
  const from = h('select', { id: 'from' }, accounts.map((a) =>
    h('option', { value: a.id, selected: a.id === draft.fromAccountId }, `${accountNumber(a.accountNumber)} · ${money(a.balance)}`)));
  const to = h('input', { id: 'to', class: 'num', inputmode: 'numeric', autocomplete: 'off', value: draft.toAccountNumber || '' });
  const preview = h('output', { class: 'amount-preview num', for: 'amount' });
  const amount = h('input', { id: 'amount', class: 'num', inputmode: 'numeric', autocomplete: 'off', value: draft.amount || '', oninput: updatePreview });
  const description = h('input', { id: 'description', maxlength: 255, autocomplete: 'off', value: draft.description || '' });
  function updatePreview() {
    const value = parseAmount(amount.value);
    preview.textContent = value ? money(value) : '';
  }
  updatePreview();
  show('Chuyển tiền', h('section', { class: 'card narrow' }, error && alertBox(error), form([
    field('Từ tài khoản', from),
    field('Số tài khoản nhận', to, '10 chữ số, tài khoản MiniBank.'),
    field('Số tiền (₫)', amount, 'Miễn phí. Tối đa 50.000.000 ₫ mỗi ngày từ một tài khoản.'), preview,
    field('Nội dung (không bắt buộc)', description),
  ], 'Tiếp tục', async () => {
    const source = accounts.find((a) => a.id === Number(from.value));
    const number = to.value.replace(/\s/g, '');
    const value = parseAmount(amount.value);
    if (!/^\d{10}$/.test(number)) throw invalid('Số tài khoản nhận phải có đúng 10 chữ số.');
    if (number === source.accountNumber) throw invalid(messageOf({ code: 'SAME_ACCOUNT_TRANSFER' }));
    if (!value) throw invalid('Số tiền phải là số nguyên lớn hơn 0 và không quá 1.000.000.000 ₫, ví dụ 150000 hoặc 150.000.');
    confirmScreen(accounts, source, {
      fromAccountId: source.id, toAccountNumber: number, amount: value, description: description.value.trim() || null,
    });
  })));
}

const transferRows = (sourceNumber, body) => [
  sourceNumber && ['Từ tài khoản', accountNumber(sourceNumber), true],
  ['Đến tài khoản', accountNumber(body.toAccountNumber), true],
  body.description && ['Nội dung', body.description],
  ['Phí', 'Miễn phí'],
];

function confirmScreen(accounts, source, body) {
  const mine = screen;
  // Moi lenh mot key. Gui lai cung lenh dung lai key nay nen khong bao gio bi tru tien hai lan (BR-08)
  const pending = { username: session().username, key: crypto.randomUUID(), sourceNumber: source.accountNumber, body, uncertain: false };
  const back = h('button', { class: 'btn', type: 'button', onclick: () => transferForm(accounts, body) }, 'Sửa lại');
  show('Xác nhận chuyển tiền', h('section', { class: 'card narrow' },
    h('p', { class: 'detail-amount num' }, money(body.amount)), details(transferRows(source.accountNumber, body)),
    alertBox('MiniBank không hiện tên người nhận. Hãy kiểm tra kỹ số tài khoản, vì chuyển xong không tự hủy được.', 'warning'),
    form([], 'Chuyển tiền', async () => {
      back.disabled = true;
      await send(pending, mine, (e) => transferForm(accounts, body, messageOf(e)));
    }), back));
}

/** Loi nghiep vu nghia la chac chan chua chuyen; mat mang, qua gio, loi 5xx thi chua biet. */
async function send(pending, mine, rejected) {
  // Ghi truoc khi gui: tab bi tai lai giua chung van con key de thu lai
  savePendingTransfer({ ...pending, uncertain: true });
  try {
    const result = await api.transfer(pending.key, pending.body);
    savePendingTransfer(null);
    if (mine === screen) successScreen(result, pending);
  } catch (e) {
    if (!e.code) throw e;
    // 401 da dua ve man hinh dang nhap; lenh van duoc giu de thu lai sau khi dang nhap
    if (e.uncertain) {
      if (mine === screen && session()) uncertainScreen(pendingTransfer());
      return;
    }
    savePendingTransfer(null);
    if (mine === screen) rejected(e);
  }
}

function successScreen(result, pending) {
  show('Chuyển tiền thành công', h('section', { class: 'card narrow' },
    h('p', { class: 'detail-amount num' }, money(result.amount)),
    details([...transferRows(pending.sourceNumber, pending.body), ['Số dư còn lại', money(result.balanceAfter), true],
      ['Thời gian', dateTime(result.createdAt), true], ['Mã giao dịch', String(result.transactionId), true]]),
    h('div', { class: 'actions' }, h('a', { class: 'btn btn-primary', href: '#/' }, 'Về danh sách tài khoản'),
      h('button', { class: 'btn', type: 'button', onclick: () => go('#/transfer') }, 'Chuyển lệnh khác'))));
}

function uncertainScreen(pending) {
  const mine = screen;
  show('Chưa rõ kết quả', h('section', { class: 'card narrow' },
    alertBox('Chưa nhận được trả lời từ MiniBank nên chưa biết lệnh này đã thực hiện hay chưa. Bấm Thử lại là an toàn: tiền chỉ bị trừ một lần.', 'warning'),
    h('p', { class: 'detail-amount num' }, money(pending.body.amount)), details(transferRows(pending.sourceNumber, pending.body)),
    form([], 'Thử lại', () => send(pending, mine, (e) => {
      show('Lệnh chưa được thực hiện', h('section', { class: 'card narrow' }, alertBox(messageOf(e)),
        h('p', {}, 'Tiền chưa bị trừ cho lệnh này.'),
        h('div', { class: 'actions' }, h('a', { class: 'btn', href: '#/' }, 'Về danh sách tài khoản'),
          h('button', { class: 'btn btn-primary', type: 'button', onclick: () => go('#/transfer') }, 'Tạo lệnh mới'))));
    })),
    h('div', { class: 'actions' },
      h('a', { class: 'btn', href: `#/accounts/${pending.body.fromAccountId}` }, 'Xem lịch sử tài khoản'),
      h('button', {
        class: 'btn btn-quiet', type: 'button', onclick() {
          if (window.confirm('Chỉ bỏ lệnh này khi bạn đã xem lịch sử và biết chắc kết quả. Bỏ lệnh?')) {
            savePendingTransfer(null);
            go('#/');
          }
        },
      }, 'Bỏ lệnh này'))));
}

// ---------- Dieu huong ----------

function render() {
  screen += 1;
  const current = session();
  if (!current) return loginScreen();
  if (current.mustChangePassword) return passwordScreen();
  const [path, search] = location.hash.replace(/^#/, '').split('?');
  if (path === '/password') return passwordScreen();
  if (current.role !== 'CUSTOMER') return staffScreen();
  const query = new URLSearchParams(search);
  const match = path.match(/^\/(accounts|transactions)\/(\d+)$/);
  if (match) return match[1] === 'accounts' ? historyScreen(match[2], query) : transactionScreen(match[2]);
  if (path === '/transfer') return transferScreen(query);
  return accountsScreen();
}

window.addEventListener('hashchange', render);
render();
